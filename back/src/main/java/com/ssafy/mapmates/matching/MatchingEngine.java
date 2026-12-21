package com.ssafy.mapmates.matching;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.ssafy.mapmates.matching.evidence.DefaultEvidenceBuilder;
import com.ssafy.mapmates.matching.evidence.EvidenceBuilder;
import com.ssafy.mapmates.matching.filter.DefaultHardConstraintFilter;
import com.ssafy.mapmates.matching.filter.HardConstraintFilter;
import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.CandidateSnapshot;
import com.ssafy.mapmates.matching.model.FilterDecision;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingEvidence;
import com.ssafy.mapmates.matching.model.MatchingResponse;
import com.ssafy.mapmates.matching.model.MatchingResult;
import com.ssafy.mapmates.matching.model.PreparedBatch;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.RejectionReason;
import com.ssafy.mapmates.matching.model.ScoredCandidate;
import com.ssafy.mapmates.matching.model.StrategyScore;
import com.ssafy.mapmates.matching.ranking.DefaultRanker;
import com.ssafy.mapmates.matching.ranking.Ranker;
import com.ssafy.mapmates.matching.strategy.MatchingStrategy;
import com.ssafy.mapmates.matching.strategy.StrategyRegistry;

/**
 * 매칭 계산의 입구. 받은 후보만 계산하고 DB, HTTP, LLM 을 부르지 않는다.
 * 흐름: 필수 조건 필터 → 전략(E0~E3)으로 점수 → 순위 → 근거 생성.
 * 점수와 순위는 여기서만 정한다. LLM 은 결과를 설명만 한다.
 */
public final class MatchingEngine {
    private final HardConstraintFilter filter;
    private final Ranker ranker;
    private final EvidenceBuilder evidenceBuilder;
    private final StrategyRegistry strategies;

    public MatchingEngine(HardConstraintFilter filter, Ranker ranker, EvidenceBuilder evidenceBuilder, StrategyRegistry strategies) {
        this.filter = filter;
        this.ranker = ranker;
        this.evidenceBuilder = evidenceBuilder;
        this.strategies = strategies;
    }

    public static MatchingEngine defaults() {
        return new MatchingEngine(new DefaultHardConstraintFilter(), new DefaultRanker(), new DefaultEvidenceBuilder(),
                StrategyRegistry.defaults());
    }

    /** 필수 조건을 통과한 후보만 남긴다. 빠진 후보는 이유별로 센다. */
    public PreparedBatch prepare(CandidateSnapshot snapshot) {
        List<PreparedCandidate> prepared = new ArrayList<>();
        Map<RejectionReason, Integer> rejections = new EnumMap<>(RejectionReason.class);
        for (MatchingCandidate candidate : snapshot.candidates()) {
            FilterDecision decision = filter.evaluate(snapshot.context(), candidate);
            if (!decision.passed()) {
                decision.reasons().forEach(reason -> rejections.merge(reason, 1, Integer::sum));
                continue;
            }
            prepared.add(new PreparedCandidate(candidate, decision.matchedItems(), decision.matchedMinutes(),
                    decision.estimatedCostKrw(), decision.hostEffectivePreferences()));
        }
        return new PreparedBatch(prepared, snapshot.candidates().size(), rejections);
    }

    /** 같은 후보 목록에 전략을 적용해 순위를 매긴다. E0~E3 비교 실험은 prepare 결과 하나로 이 메서드를 여러 번 부른다. */
    public List<ScoredCandidate> execute(MatchingContext context, List<PreparedCandidate> candidates, MatchingStrategy strategy, int topK) {
        List<ScoredCandidate> scored = candidates.stream()
                .map(candidate -> new ScoredCandidate(candidate, strategy.evaluate(context, candidate)))
                .toList();
        return ranker.rank(scored, topK);
    }

    public MatchingEvidence explain(MatchingContext context, ScoredCandidate candidate) {
        return evidenceBuilder.build(context, candidate);
    }

    /** 필터부터 근거 생성까지 한 번에 실행한다. topK 가 0 이하면 정책의 기본값을 쓴다. */
    public MatchingResponse run(CandidateSnapshot snapshot, AlgorithmType algorithm, int topK) {
        MatchingContext context = snapshot.context();
        PreparedBatch batch = prepare(snapshot);
        List<ScoredCandidate> ranked = execute(context, batch.prepared(), strategies.get(algorithm), context.policy().clampTopK(topK));

        List<MatchingResult> results = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) results.add(toResult(i + 1, context, ranked.get(i)));
        return new MatchingResponse(List.copyOf(results), algorithm, context.policy().version(), context.snapshotAt(),
                batch.retrievedCount(), batch.prepared().size(), batch.rejectionCounts());
    }

    private MatchingResult toResult(int rank, MatchingContext context, ScoredCandidate scored) {
        PreparedCandidate prepared = scored.candidate();
        StrategyScore score = scored.score();
        MatchingEvidence evidence = explain(context, scored);
        return new MatchingResult(rank, prepared.candidate().postId(), prepared.candidate().hostMemberId(), score.algorithm(),
                evidence.scoreAB(), evidence.scoreBA(), evidence.reciprocalScore(), score.rankingScore(),
                displayScore(score.rankingScore()), score.status(),
                prepared.matchedItems().stream().map(RecruitableItem::planItemId).toList(),
                prepared.matchedMinutes(), prepared.estimatedCostKrw(), evidence);
    }

    /** 화면 표시 점수: 0~100, 소수 둘째 자리. 점수가 없으면 0 이 아니라 null 이다. */
    static Double displayScore(Double score) {
        if (score == null) return null;
        return BigDecimal.valueOf(score).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
