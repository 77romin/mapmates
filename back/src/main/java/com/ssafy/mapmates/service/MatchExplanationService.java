package com.ssafy.mapmates.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MatchDao;
import com.ssafy.mapmates.dao.MatchLlmDao;
import com.ssafy.mapmates.dto.match.CandidateItemRow;
import com.ssafy.mapmates.dto.match.ExplainResultRow;
import com.ssafy.mapmates.dto.match.ExplanationResponse;
import com.ssafy.mapmates.dto.match.MatchRun;
import com.ssafy.mapmates.dto.match.PlaceRow;
import com.ssafy.mapmates.llm.ExplainFact;
import com.ssafy.mapmates.llm.ExplainInput;
import com.ssafy.mapmates.llm.ExplainLabels;
import com.ssafy.mapmates.llm.Explanation;
import com.ssafy.mapmates.llm.ExplanationTemplates;
import com.ssafy.mapmates.llm.ExplanationValidator;
import com.ssafy.mapmates.llm.LlmClient;
import com.ssafy.mapmates.llm.LlmException;
import com.ssafy.mapmates.llm.LlmReply;
import com.ssafy.mapmates.matching.model.ReasonCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 추천 이유 설명 (E3, LLM 설계 3장). 엔진 근거(match_results.evidence)에서 공개해도 되는 것만 골라 LLM 에 넘긴다.
 * 상위 3개만 한 번에 묶어 부르고, 4위 아래·8초 초과·검증 실패는 템플릿 문장을 준다. LLM 이 실패해도 늘 200 이다.
 * 설명 문장은 DB 에 두지 않고 메모리 캐시에만 둔다. 근거가 남아 있어 언제든 다시 만들 수 있다.
 */
@Service
@Slf4j
public class MatchExplanationService {
    static final Duration TIMEOUT = Duration.ofSeconds(8);
    static final int LLM_TOP = 3;
    static final int MAX_DIFFERENCES = 2;
    private static final double TEMPERATURE = 0.3;
    private static final int CACHE_SIZE = 1000;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final LlmClient llm;
    private final MatchDao matchDao;
    private final MatchLlmDao dao;
    private final ObjectMapper json;
    private final String system;
    private final Map<Integer, ExplanationResponse.Item> cache = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, ExplanationResponse.Item> eldest) {
            return size() > CACHE_SIZE;
        }
    });

    public MatchExplanationService(LlmClient llm, MatchDao matchDao, MatchLlmDao dao, ObjectMapper json,
            @Value("classpath:prompts/explain.txt") Resource prompt) {
        this.llm = llm;
        this.matchDao = matchDao;
        this.dao = dao;
        this.json = json;
        this.system = MatchCriteriaService.read(prompt);
    }

    /** 엔진 근거 JSON 가운데 설명에 쓰는 칸. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Evidence(List<Integer> matchedPlanItemIds, long matchedMinutes, Long estimatedCostKrw, List<Factor> factorEvidence) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Factor(String factor, String direction, Double score, double weight, String reasonCode, Map<String, Object> safeFacts) {
    }

    public ExplanationResponse explain(int memberId, int runId, List<Integer> resultIds) {
        MatchRun run = matchDao.findRun(runId);
        if (run == null) throw new ApiException(ErrorCode.MATCH_RUN_NOT_FOUND);
        if (run.getMemberId() != memberId) throw new ApiException(ErrorCode.FORBIDDEN);

        List<ExplainResultRow> all = dao.findResults(runId);
        List<ExplainResultRow> rows;
        if (resultIds == null || resultIds.isEmpty()) {
            rows = all.stream().limit(LLM_TOP).toList();
        } else {
            Set<Integer> wanted = Set.copyOf(resultIds);
            rows = all.stream().filter(r -> wanted.contains(r.getId())).toList();
        }
        if (rows.isEmpty()) return new ExplanationResponse(List.of());

        Map<Integer, ExplainInput> inputs = inputs(rows);
        Map<Integer, ExplanationResponse.Item> out = new HashMap<>();
        List<ExplainResultRow> toLlm = new ArrayList<>();
        for (ExplainResultRow r : rows) {
            ExplanationResponse.Item cached = cache.get(r.getId());
            if (cached != null) out.put(r.getId(), cached);
            else if (r.getRankNo() <= LLM_TOP && !inputs.get(r.getId()).facts().isEmpty()) toLlm.add(r);
            else out.put(r.getId(), item(r.getId(), "TEMPLATE", ExplanationTemplates.of(inputs.get(r.getId()))));
        }
        if (!toLlm.isEmpty()) out.putAll(callLlm(runId, toLlm, inputs));

        return new ExplanationResponse(rows.stream().map(r -> out.get(r.getId())).toList());
    }

    /** 상위 결과를 한 번에 설명한다. 통과한 것만 LLM 으로 두고 캐시에 넣는다. 나머지는 템플릿이다. */
    private Map<Integer, ExplanationResponse.Item> callLlm(int runId, List<ExplainResultRow> rows, Map<Integer, ExplainInput> inputs) {
        Map<Integer, ExplanationResponse.Item> out = new HashMap<>();
        Map<Integer, Explanation> byPost = new HashMap<>();
        boolean called = false;
        try {
            String user = json.writeValueAsString(Map.of("results", rows.stream().map(r -> inputs.get(r.getId())).toList()));
            LlmReply reply = llm.call(system, user, TEMPERATURE, TIMEOUT);
            called = true;
            Explanation.Batch batch = parse(reply.text());
            if (batch != null && batch.explanations() != null) {
                for (Explanation e : batch.explanations()) {
                    if (e != null && e.postId() != null) byPost.putIfAbsent(e.postId(), e);
                }
            }
            boolean allValid = true;
            for (ExplainResultRow r : rows) {
                ExplainInput input = inputs.get(r.getId());
                Explanation e = byPost.get(input.postId());
                if (ExplanationValidator.valid(input, e)) {
                    ExplanationResponse.Item item = item(r.getId(), "LLM", e);
                    cache.put(r.getId(), item);
                    out.put(r.getId(), item);
                } else {
                    allValid = false;
                    out.put(r.getId(), item(r.getId(), "TEMPLATE", ExplanationTemplates.of(input)));
                }
            }
            dao.addUsage(runId, reply.promptTokens(), reply.completionTokens(), reply.latencyMs(), allValid);
        } catch (LlmException e) {
            log.warn("이유 설명 LLM 호출 실패: {}", e.getMessage());
            dao.addUsage(runId, 0, 0, e.latencyMs(), false);
        }
        if (!called) {
            for (ExplainResultRow r : rows) out.put(r.getId(), item(r.getId(), "TEMPLATE", ExplanationTemplates.of(inputs.get(r.getId()))));
        }
        return out;
    }

    private Explanation.Batch parse(String text) {
        if (text == null) return null;
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            return json.readValue(text.substring(start, end + 1), Explanation.Batch.class);
        } catch (JacksonException e) {
            log.warn("이유 설명 응답을 JSON 으로 읽지 못했어요: {}", e.getOriginalMessage());
            return null;
        }
    }

    // ---- 입력 만들기 ----

    private Map<Integer, ExplainInput> inputs(List<ExplainResultRow> rows) {
        List<Integer> postIds = rows.stream().map(ExplainResultRow::getPostId).distinct().toList();
        Map<Integer, String> titles = new HashMap<>();
        for (PlaceRow p : dao.findPostTitles(postIds)) titles.put(p.getId(), p.getName());
        Map<Integer, CandidateItemRow> items = new HashMap<>();
        for (CandidateItemRow i : matchDao.findCandidateItems(postIds)) items.put(i.getPlanItemId(), i);

        Map<Integer, ExplainInput> out = new HashMap<>();
        for (ExplainResultRow r : rows) {
            Evidence ev = evidence(r.getEvidence());
            List<ExplainInput.Item> matched = new ArrayList<>();
            for (Integer id : ev.matchedPlanItemIds() == null ? List.<Integer>of() : ev.matchedPlanItemIds()) {
                CandidateItemRow i = items.get(id);
                if (i != null) matched.add(new ExplainInput.Item(i.getPlaceName(), localTime(i)));
            }
            out.put(r.getId(), new ExplainInput(r.getPostId(), titles.get(r.getPostId()), matched, ev.matchedMinutes(),
                    ev.estimatedCostKrw(), facts(ev.factorEvidence())));
        }
        return out;
    }

    private Evidence evidence(String text) {
        if (text == null) return new Evidence(List.of(), 0, null, List.of());
        try {
            return json.readValue(text, Evidence.class);
        } catch (JacksonException e) {
            log.warn("추천 근거를 읽지 못했어요: {}", e.getOriginalMessage());
            return new Evidence(List.of(), 0, null, List.of());
        }
    }

    /**
     * 근거에 F1… 와 kind 를 붙인다. 맞춰볼 점은 점수를 많이 깎은 순(weight × (1 − score))으로 2개만 남긴다.
     * 모집자 쪽(B_TO_A) 값은 엔진이 이미 비워 둔다. 여기서도 한 번 더 비운다.
     */
    static List<ExplainFact> facts(List<Factor> raw) {
        if (raw == null) return List.of();
        List<Factor> known = raw.stream().filter(f -> f != null && kind(f.reasonCode()) != null).toList();
        List<Factor> differences = known.stream().filter(f -> "DIFFERENCE".equals(kind(f.reasonCode())))
                .sorted(Comparator.comparingDouble((Factor f) -> f.weight() * (1 - (f.score() == null ? 0 : f.score()))).reversed())
                .limit(MAX_DIFFERENCES).toList();
        List<ExplainFact> out = new ArrayList<>();
        for (Factor f : known) {
            String kind = kind(f.reasonCode());
            if ("DIFFERENCE".equals(kind) && !differences.contains(f)) continue;
            Map<String, Object> safe = "B_TO_A".equals(f.direction()) || f.safeFacts() == null ? Map.of() : labeled(f.safeFacts());
            out.add(new ExplainFact("F" + (out.size() + 1), f.factor(), f.direction(), f.reasonCode(), kind, safe));
        }
        return out;
    }

    private static String kind(String reasonCode) {
        try {
            return ReasonCode.valueOf(reasonCode).kind().name();
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    /** 관심사 코드는 한국어 이름으로 바꾼다. LLM 이 코드를 그대로 쓰지 않게 한다. */
    private static Map<String, Object> labeled(Map<String, Object> facts) {
        Map<String, Object> out = new LinkedHashMap<>();
        facts.forEach((k, v) -> {
            if (v instanceof List<?> list && k.endsWith("Interests")) out.put(k, list.stream().map(ExplainLabels::interest).toList());
            else out.put(k, v);
        });
        return out;
    }

    private static String localTime(CandidateItemRow i) {
        ZoneId zone = i.getTimeZone() == null ? ZoneId.of("Asia/Seoul") : ZoneId.of(i.getTimeZone());
        var start = at(i.getStartAtUtc(), zone);
        var end = at(i.getEndAtUtc(), zone);
        return start.format(DAY) + " " + start.format(TIME) + "-" + end.format(TIME);
    }

    private static java.time.ZonedDateTime at(LocalDateTime utc, ZoneId zone) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone);
    }

    private static ExplanationResponse.Item item(int resultId, String source, Explanation e) {
        List<ExplanationResponse.Point> points = e.points().stream().map(p -> new ExplanationResponse.Point(p.kind(), p.text())).toList();
        return new ExplanationResponse.Item(resultId, source, "TEMPLATE".equals(source) ? null : e.summary(), points);
    }
}
