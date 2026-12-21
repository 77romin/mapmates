package com.ssafy.mapmates.matching.model;

import java.util.List;

/** 순위가 매겨진 추천 하나. displayScore 는 0~100 (소수 둘째 자리), 점수가 없으면 null 이다. */
public record MatchingResult(
        int rank,
        int postId,
        int hostMemberId,
        AlgorithmType algorithm,
        Double scoreAB,
        Double scoreBA,
        Double reciprocalScore,
        Double rankingScore,
        Double displayScore,
        ScoreStatus scoreStatus,
        List<Integer> matchedPlanItemIds,
        long matchedMinutes,
        Long estimatedCostKrw,
        MatchingEvidence evidence) {
}
