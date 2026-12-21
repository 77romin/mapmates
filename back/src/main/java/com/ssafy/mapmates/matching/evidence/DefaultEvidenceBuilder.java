package com.ssafy.mapmates.matching.evidence;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.DirectionalScore;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingEvidence;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.PublicFactorEvidence;
import com.ssafy.mapmates.matching.model.ReasonCode;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.ScoredCandidate;
import com.ssafy.mapmates.matching.model.StrategyScore;

/**
 * 추천 이유 설명에 넘길 근거를 만든다.
 * 값은 허용 목록에 있는 이름만 싣고, 모집자 쪽(B_TO_A) 근거는 값을 비운다. 모집자의 비공개 선호를 지키기 위해서다.
 */
public final class DefaultEvidenceBuilder implements EvidenceBuilder {
    private static final Set<String> SAFE_FACTS = Set.of("paceDifference", "estimatedCostKrw", "overKrw", "underKrw",
            "commonInterests", "missingInterests", "actualStartTime", "differenceMinutes", "missingSide");

    @Override
    public MatchingEvidence build(MatchingContext context, ScoredCandidate scored) {
        PreparedCandidate prepared = scored.candidate();
        StrategyScore score = scored.score();

        List<PublicFactorEvidence> evidence = new ArrayList<>();
        Map<Factor, Set<ReasonCode.Kind>> kinds = new LinkedHashMap<>();
        collect(score.scoreAB(), evidence, kinds);
        collect(score.scoreBA(), evidence, kinds);

        // 한 방향이라도 다르면 맞춰볼 점이다. 양쪽 다 모르면 모르는 항목이다.
        Set<Factor> matched = EnumSet.noneOf(Factor.class);
        Set<Factor> differences = EnumSet.noneOf(Factor.class);
        Set<Factor> unknown = EnumSet.noneOf(Factor.class);
        kinds.forEach((factor, set) -> {
            if (set.contains(ReasonCode.Kind.DIFFERENCE)) differences.add(factor);
            else if (set.contains(ReasonCode.Kind.MATCH)) matched.add(factor);
            else unknown.add(factor);
        });

        boolean reciprocal = score.scoreAB() != null && score.scoreBA() != null;
        return new MatchingEvidence(
                prepared.candidate().postId(),
                prepared.matchedItems().stream().map(RecruitableItem::planItemId).toList(),
                true,
                prepared.matchedMinutes(),
                prepared.estimatedCostKrw(),
                score.scoreAB() == null ? null : score.scoreAB().score(),
                score.scoreBA() == null ? null : score.scoreBA().score(),
                reciprocal ? score.rankingScore() : null,
                List.copyOf(evidence), Set.copyOf(matched), Set.copyOf(differences), Set.copyOf(unknown),
                score.algorithm().name(), context.policy().version(), context.snapshotAt());
    }

    private void collect(DirectionalScore directional, List<PublicFactorEvidence> evidence, Map<Factor, Set<ReasonCode.Kind>> kinds) {
        if (directional == null) return;
        for (FactorScore factor : directional.factors()) {
            Map<String, Object> safeFacts = new LinkedHashMap<>();
            if (factor.direction() == Direction.A_TO_B) {
                factor.internalFacts().forEach((name, value) -> {
                    if (SAFE_FACTS.contains(name)) safeFacts.put(name, value);
                });
            }
            evidence.add(new PublicFactorEvidence(factor.factor(), factor.direction(), factor.score(), factor.weight(),
                    factor.reasonCode().name(), Map.copyOf(safeFacts)));
            kinds.computeIfAbsent(factor.factor(), f -> EnumSet.noneOf(ReasonCode.Kind.class)).add(factor.reasonCode().kind());
        }
    }
}
