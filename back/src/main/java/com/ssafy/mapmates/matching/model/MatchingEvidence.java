package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** 추천 이유 설명에 넘기는 근거. 공개해도 되는 값만 담는다. */
public record MatchingEvidence(
        int postId,
        List<Integer> matchedPlanItemIds,
        boolean hardConstraintsPassed,
        long matchedMinutes,
        Long estimatedCostKrw,
        Double scoreAB,
        Double scoreBA,
        Double reciprocalScore,
        List<PublicFactorEvidence> factorEvidence,
        Set<Factor> matchedFactors,
        Set<Factor> differences,
        Set<Factor> unknownFactors,
        String algorithmVersion,
        String policyVersion,
        Instant evaluatedAt) {
}
