package com.ssafy.mapmates.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MatchDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.match.CandidateItemRow;
import com.ssafy.mapmates.dto.match.CandidatePostRow;
import com.ssafy.mapmates.dto.match.MatchResultRow;
import com.ssafy.mapmates.dto.match.MatchRun;
import com.ssafy.mapmates.dto.match.MatchRunRequest;
import com.ssafy.mapmates.dto.match.MatchRunResponse;
import com.ssafy.mapmates.dto.match.OccupiedRow;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;
import com.ssafy.mapmates.matching.MatchingEngine;
import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.CandidateSnapshot;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.MatchingResponse;
import com.ssafy.mapmates.matching.model.MatchingResult;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

/** 확인한 조건으로 검색·추천 (E2). 후보를 읽어 엔진에 넘기고, 실행과 결과를 기록한다. */
@Service
@RequiredArgsConstructor
public class MatchService {
    /** 한 번에 엔진에 넘기는 후보 수의 상한. 최근 모집글부터 읽는다. */
    static final int CANDIDATE_LIMIT = 300;
    private static final AlgorithmType ALGORITHM = AlgorithmType.E3_RECIPROCAL;
    private static final String ALGORITHM_CODE = "E3";

    private final MatchDao matchDao;
    private final MemberDao memberDao;
    private final ObjectMapper json;
    private final MatchingEngine engine = MatchingEngine.defaults();

    @Transactional
    public MatchRunResponse run(int memberId, MatchRunRequest req) {
        MatchRunRequest.Criteria c = req.criteria();
        if (!c.confirmed()) throw new ApiException(ErrorCode.MATCH_CRITERIA_UNCONFIRMED);
        if (c.unresolvedFields() != null && !c.unresolvedFields().isEmpty()) {
            throw new ApiException(ErrorCode.MATCH_CRITERIA_UNCONFIRMED, "아직 정하지 않은 조건이 있어요: " + String.join(", ", c.unresolvedFields()));
        }
        MatchingCriteria criteria;
        try {
            criteria = MatchSnapshotAssembler.criteria(c);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "검색 조건의 값을 확인해 주세요");
        }

        MatchRun existing = req.runId() == null ? null : requireOwnRun(memberId, req.runId());

        Member me = memberDao.findById(memberId);
        if (me == null || me.getPace() == null) throw new ApiException(ErrorCode.TRAVEL_PROFILE_REQUIRED);

        // ---- 후보 읽기 ----
        Set<String> countries = new LinkedHashSet<>();
        criteria.destinations().forEach(d -> countries.add(d.countryCode()));
        List<CandidatePostRow> posts = matchDao.findCandidatePosts(memberId, countries, CANDIDATE_LIMIT);
        List<CandidateItemRow> items = posts.isEmpty() ? List.of()
                : matchDao.findCandidateItems(posts.stream().map(CandidatePostRow::getPostId).toList());

        Set<Integer> memberIds = new HashSet<>();
        memberIds.add(memberId);
        posts.forEach(p -> memberIds.add(p.getHostId()));
        List<OccupiedRow> occupied = matchDao.findOccupied(memberIds);
        Set<Integer> occupiedItemIds = new HashSet<>();
        occupied.forEach(o -> occupiedItemIds.add(o.getPlanItemId()));
        items.stream().filter(i -> i.isOpen() && i.getMaxMates() > 1).forEach(i -> occupiedItemIds.remove(i.getPlanItemId()));

        List<MatchingCandidate> candidates = MatchSnapshotAssembler.candidates(posts, items, json);
        MatchingContext context = new MatchingContext(memberId, MatchSnapshotAssembler.profile(me), criteria, Instant.now(),
                new HashSet<>(matchDao.findBlockedMemberIds(memberId)), new HashSet<>(matchDao.findActiveApplicationPostIds(memberId)),
                MatchSnapshotAssembler.occupiedByMember(occupied), occupiedItemIds, MatchingPolicy.defaults());

        // ---- 계산 ----
        MatchingResponse matched = engine.run(new CandidateSnapshot(context, candidates), ALGORITHM, req.size() == null ? 0 : req.size());

        // ---- 기록 ----
        int runId = saveRun(memberId, existing, c, matched);
        Map<Integer, CandidatePostRow> postById = new HashMap<>();
        posts.forEach(p -> postById.put(p.getPostId(), p));
        Map<Integer, CandidateItemRow> itemById = new HashMap<>();
        items.forEach(i -> itemById.put(i.getPlanItemId(), i));

        List<MatchRunResponse.Result> results = new ArrayList<>();
        for (MatchingResult r : matched.results()) {
            MatchResultRow row = new MatchResultRow();
            row.setRunId(runId);
            row.setPostId(r.postId());
            row.setRankNo(r.rank());
            row.setScoreAb(r.scoreAB());
            row.setScoreBa(r.scoreBA());
            row.setScoreFinal(r.rankingScore());
            row.setMatchedPlanItemIds(json.writeValueAsString(r.matchedPlanItemIds()));
            row.setEvidence(json.writeValueAsString(r.evidence()));
            matchDao.insertResult(row);
            results.add(toResult(row.getId(), r, postById.get(r.postId()), itemById, criteria));
        }
        return new MatchRunResponse(runId, ALGORITHM_CODE, matched.retrievedCandidateCount(), matched.eligibleCandidateCount(), results);
    }

    private MatchRun requireOwnRun(int memberId, int runId) {
        MatchRun run = matchDao.findRun(runId);
        if (run == null) throw new ApiException(ErrorCode.MATCH_RUN_NOT_FOUND);
        if (run.getMemberId() != memberId) throw new ApiException(ErrorCode.FORBIDDEN);
        return run;
    }

    /**
     * 문장으로 시작한 실행(E1)이 있으면 그 줄에 결과를 채운다.
     * 같은 실행으로 조건을 고쳐 다시 검색하면, 앞 결과를 지우지 않고 같은 문장으로 새 실행을 만든다.
     */
    private int saveRun(int memberId, MatchRun existing, MatchRunRequest.Criteria criteria, MatchingResponse matched) {
        MatchRun run = new MatchRun();
        run.setMemberId(memberId);
        run.setQueryText(existing == null ? null : existing.getQueryText());
        run.setCriteria(json.writeValueAsString(criteria));
        run.setAlgorithmCode(ALGORITHM.name());
        run.setAlgorithmVersion(matched.results().isEmpty() ? null : matched.results().get(0).evidence().algorithmVersion());
        run.setPolicyVersion(matched.policyVersion());
        run.setCandidateCount(matched.retrievedCandidateCount());
        run.setEligibleCount(matched.eligibleCandidateCount());
        run.setResultCount(matched.results().size());
        if (existing != null) {
            run.setId(existing.getId());
            if (matchDao.updateRun(run) == 1) return existing.getId();
            run.setId(null);
        }
        matchDao.insertRun(run);
        return run.getId();
    }

    private static MatchRunResponse.Result toResult(int resultId, MatchingResult r, CandidatePostRow post,
            Map<Integer, CandidateItemRow> itemById, MatchingCriteria criteria) {
        List<MatchRunResponse.Item> matchedItems = new ArrayList<>();
        String cover = null;
        for (Integer id : r.matchedPlanItemIds()) {
            CandidateItemRow item = itemById.get(id);
            if (item == null) continue;
            if (cover == null) cover = item.getImageUrl();
            matchedItems.add(new MatchRunResponse.Item(item.getPlanItemId(), item.getPlaceName(),
                    CompanionService.localTime(item.getStartAtUtc(), item.getTimeZone()),
                    CompanionService.localTime(item.getEndAtUtc(), item.getTimeZone()), item.getTimeZone()));
        }
        List<MatchRunResponse.Evidence> evidence = r.evidence().factorEvidence().stream()
                .map(e -> new MatchRunResponse.Evidence(e.factor().name(), e.direction().name(), e.reasonCode(), e.safeFacts()))
                .toList();
        MemberSummaryResponse host = new MemberSummaryResponse(post.getHostId(), post.getHostNickname(),
                MemberMapping.profileImageUrl(post.getHostProfileImageKey()), post.getHostGrade(), false);
        return new MatchRunResponse.Result(resultId, r.rank(), r.postId(), post.getTitle(), post.getCategory(), cover, host,
                r.rankingScore(), r.scoreAB(), r.scoreBA(), r.matchedPlanItemIds(), r.matchedMinutes(), r.estimatedCostKrw(),
                hardPassText(criteria), evidence, matchedItems);
    }

    /** 통과한 필수 조건을 한 문장으로. 건 조건만 이름을 넣는다. */
    static String hardPassText(MatchingCriteria criteria) {
        List<String> names = new ArrayList<>(List.of("지역", "날짜"));
        if (!criteria.hardConstraints().allowedPartnerGenders().isEmpty()) names.add("성별");
        if (criteria.hardConstraints().maxBudgetKrw() != null) names.add("예산");
        if (criteria.hardConstraints().minSharedMinutes() != null) names.add("동행 시간");
        if (!criteria.hardConstraints().requiredPartnerInterests().isEmpty()) names.add("관심사");
        return "요청한 " + String.join("·", names) + " 조건을 모두 충족해요.";
    }
}
