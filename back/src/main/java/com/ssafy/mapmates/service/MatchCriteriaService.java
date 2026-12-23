package com.ssafy.mapmates.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MatchLlmDao;
import com.ssafy.mapmates.dto.match.CriteriaExtractRequest;
import com.ssafy.mapmates.dto.match.CriteriaExtractResponse;
import com.ssafy.mapmates.dto.match.MatchRun;
import com.ssafy.mapmates.dto.match.PlaceRow;
import com.ssafy.mapmates.llm.CriteriaDraft;
import com.ssafy.mapmates.llm.CriteriaDraftConverter;
import com.ssafy.mapmates.llm.LlmClient;
import com.ssafy.mapmates.llm.LlmException;
import com.ssafy.mapmates.llm.LlmReply;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * 문장에서 조건 뽑기 (E1, LLM 설계 1장). LLM 이 낸 초안을 서버가 검증·변환해 확인 전 조건(confirmed=false)으로 돌려준다.
 * 이때 match_runs 한 줄을 만들고 LLM 사용량을 남긴다. 검색(E2)은 같은 runId 로 이 줄을 이어서 채운다.
 * LLM 이 답하지 못하면 503 LLM_UNAVAILABLE 과 fallback=FORM 을 준다. 화면은 빈 조건 폼을 보여 준다.
 */
@Service
@Slf4j
public class MatchCriteriaService {
    static final Duration TIMEOUT = Duration.ofSeconds(8);
    private static final double TEMPERATURE = 0.0;
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Seoul");

    private final LlmClient llm;
    private final MatchLlmDao dao;
    private final ObjectMapper json;
    private final CriteriaDraftConverter converter;
    private final String systemTemplate;

    public MatchCriteriaService(LlmClient llm, MatchLlmDao dao, ObjectMapper json,
            @Value("classpath:prompts/criteria-extract.txt") Resource prompt) {
        this.llm = llm;
        this.dao = dao;
        this.json = json;
        this.converter = new CriteriaDraftConverter(this::resolve);
        this.systemTemplate = read(prompt);
    }

    /** 트랜잭션을 두지 않는다. 실패해도 실행 기록(llm_success=false)은 남겨야 해서다. */
    public CriteriaExtractResponse extract(int memberId, CriteriaExtractRequest req) {
        String queryText = req.queryText().trim();
        ZoneId zone = zone(req.timeZone());
        LocalDate today = LocalDate.now(zone);
        String system = systemTemplate.replace("{today}", today.toString())
                .replace("{weekday}", today.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN))
                .replace("{timeZone}", zone.getId());

        int promptTokens = 0;
        int completionTokens = 0;
        long latency = 0;
        CriteriaDraft draft = null;
        String user = queryText;
        // JSON 을 못 읽으면 오류를 알려 주고 한 번만 다시 부른다. 시간 초과는 다시 부르지 않는다
        for (int attempt = 0; attempt < 2 && draft == null; attempt++) {
            LlmReply reply;
            try {
                reply = llm.call(system, user, TEMPERATURE, TIMEOUT);
            } catch (LlmException e) {
                log.warn("조건 뽑기 LLM 호출 실패: {}", e.getMessage());
                latency += e.latencyMs();
                break;
            }
            promptTokens += reply.promptTokens();
            completionTokens += reply.completionTokens();
            latency += reply.latencyMs();
            draft = parse(reply.text());
            if (draft == null) {
                user = queryText + "\n\n(앞 답은 JSON 으로 읽을 수 없었다. 설명 없이 JSON 객체 하나만 다시 출력해.)";
            }
        }

        MatchRun run = new MatchRun();
        run.setMemberId(memberId);
        run.setQueryText(queryText);
        dao.insertExtractRun(run, promptTokens, completionTokens, latency, draft != null);
        if (draft == null) {
            throw new ApiException(ErrorCode.LLM_UNAVAILABLE, ErrorCode.LLM_UNAVAILABLE.message(), Map.of("fallback", "FORM"));
        }

        CriteriaDraftConverter.Result result = converter.convert(draft, queryText, today);
        return new CriteriaExtractResponse(run.getId(), result.criteria(), result.fieldSources(), result.questions());
    }

    /** 코드 블록이나 앞뒤 말이 붙어 와도 가장 바깥 { } 만 읽는다. 못 읽으면 null. */
    CriteriaDraft parse(String text) {
        if (text == null) return null;
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JsonNode tree = json.readTree(text.substring(start, end + 1));
            if (tree.get("soft") instanceof ObjectNode soft) fixPace(soft);
            return json.treeToValue(tree, CriteriaDraft.class);
        } catch (JacksonException e) {
            log.warn("조건 뽑기 응답을 JSON 으로 읽지 못했어요: {}", e.getOriginalMessage());
            return null;
        }
    }

    /**
     * 여행 속도는 1~5 숫자여야 하는데 LLM 이 "SLOW", "천천히" 같은 글자로 답할 때가 있다.
     * 아는 말이면 숫자로 바꾸고, 모르는 말이면 그 칸만 비운다. 속도 하나 때문에 조건 전체를 버리지 않는다.
     */
    private static void fixPace(ObjectNode soft) {
        JsonNode pace = soft.get("preferredPace");
        if (pace == null || pace.isNull() || pace.isIntegralNumber()) return;
        String word = pace.asString("").trim().toUpperCase(Locale.ROOT).replace(" ", "");
        Integer value = switch (word) {
            case "1", "VERY_SLOW", "VERYSLOW", "아주느긋하게", "아주여유롭게", "아주느긋", "아주여유" -> 1;
            case "2", "SLOW", "RELAXED", "천천히", "느긋하게", "느긋", "여유롭게", "여유" -> 2;
            case "3", "NORMAL", "MEDIUM", "MODERATE", "보통" -> 3;
            case "4", "FAST", "ACTIVE", "부지런히", "빠르게", "알차게" -> 4;
            case "5", "VERY_FAST", "VERYFAST", "아주부지런히", "빡빡하게", "빡세게" -> 5;
            default -> null;
        };
        if (value == null) soft.putNull("preferredPace");
        else soft.put("preferredPace", value);
    }

    /** 전체 이름으로 말한 도를 줄임말로 바꾼다 (DB 시도 이름이 "강원특별자치도"·"충북"처럼 제각각이라 둘 다 찾는다). */
    private static final Map<String, String> SIDO_ALIASES = Map.of(
            "충청북도", "충북", "충청남도", "충남", "경상북도", "경북", "경상남도", "경남",
            "전라북도", "전북", "전라남도", "전남");

    /**
     * LLM 이 "강원도", "부산 해운대", "강원도 설악산"처럼 문장 속 이름을 그대로 주면 그대로는 못 찾는다.
     * 이름 그대로 → 행정 구역 꼬리(도·특별자치도·광역시 등)를 뗀 이름 → 띄어쓴 낱말(뒤에서부터, 더 좁은 곳 먼저) 순서로 찾는다.
     */
    private CriteriaDraftConverter.Resolved resolve(String countryCode, String name) {
        for (String candidate : placeCandidates(name)) {
            CriteriaDraftConverter.Resolved r = resolveOne(countryCode, candidate);
            if (r != null) return r;
        }
        String[] words = name.trim().split("\\s+");
        for (int i = words.length - 1; words.length > 1 && i >= 0; i--) {
            for (String candidate : placeCandidates(words[i])) {
                CriteriaDraftConverter.Resolved r = resolveOne(countryCode, candidate);
                if (r != null) return r;
            }
        }
        return null;
    }

    static List<String> placeCandidates(String name) {
        String n = name.trim();
        List<String> out = new ArrayList<>(List.of(n));
        if (SIDO_ALIASES.containsKey(n)) out.add(SIDO_ALIASES.get(n));
        for (String tail : List.of("특별자치도", "특별자치시", "특별시", "광역시", "도")) {
            if (n.length() > tail.length() + 1 && n.endsWith(tail)) {
                out.add(n.substring(0, n.length() - tail.length()));
                break;
            }
        }
        return out;
    }

    /** 국내는 시도 → 구군 순서로, 해외는 도시 이름으로 찾는다. 나라 코드가 틀려도 이름으로 한 번 더 찾는다. */
    private CriteriaDraftConverter.Resolved resolveOne(String countryCode, String name) {
        if (countryCode == null || "KR".equals(countryCode)) {
            PlaceRow sido = dao.findSido(name);
            if (sido != null) return resolved(sido);
            List<PlaceRow> guguns = dao.findGuguns(name);
            // 같은 이름 구군이 여러 시도에 있으면 고르지 않는다 (예: 중구)
            if (guguns.size() == 1) return resolved(guguns.get(0));
            if (countryCode != null) return null;
        }
        PlaceRow city = dao.findCity(countryCode, name);
        if (city == null && countryCode != null) city = dao.findCity(null, name);
        return city == null ? null : resolved(city);
    }

    private static CriteriaDraftConverter.Resolved resolved(PlaceRow r) {
        return new CriteriaDraftConverter.Resolved(r.getCountryCode(), r.getCityId(), r.getAreaCode(), r.getSiGunGuCode(), r.getTimeZone());
    }

    private static ZoneId zone(String timeZone) {
        if (timeZone == null || timeZone.isBlank()) return DEFAULT_ZONE;
        try {
            return ZoneId.of(timeZone.trim());
        } catch (DateTimeException e) {
            return DEFAULT_ZONE;
        }
    }

    static String read(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
