package com.ssafy.mapmates.matching.policy;

import java.util.EnumMap;
import java.util.Map;

import com.ssafy.mapmates.matching.model.Factor;

/** 가중치와 계산 기준을 한 곳에서 관리한다. 값을 바꾸면 version 도 함께 바꾼다. */
public record MatchingPolicy(
        String version,
        Map<Factor, Double> weights,
        int minComparableFactors,
        double minCoverage,
        int timeNormalizationMinutes,
        int defaultTopK,
        int maxTopK,
        int pageSize,
        int maxCandidates) {

    public MatchingPolicy {
        if (weights == null || !weights.keySet().containsAll(java.util.EnumSet.allOf(Factor.class))) {
            throw new IllegalArgumentException("Every factor needs a weight");
        }
        double sum = 0;
        for (double w : weights.values()) {
            if (!Double.isFinite(w) || w < 0) throw new IllegalArgumentException("Invalid weight");
            sum += w;
        }
        if (Math.abs(sum - 1.0) > 1e-9) throw new IllegalArgumentException("Weights must sum to 1");
        if (timeNormalizationMinutes <= 0 || defaultTopK < 1 || maxTopK < defaultTopK) {
            throw new IllegalArgumentException("Invalid policy limits");
        }
        weights = Map.copyOf(new EnumMap<>(weights));
    }

    public static MatchingPolicy defaults() {
        return new MatchingPolicy("MATCHING-1.0",
                Map.of(Factor.PACE, 0.30, Factor.BUDGET, 0.30, Factor.INTERESTS, 0.25, Factor.START_TIME, 0.15),
                2, 0.50, 720, 10, 50, 200, 1000);
    }

    public double weight(Factor factor) {
        return weights.get(factor);
    }

    /** 요청한 K 를 허용 범위로 맞춘다. 0 이하면 기본값을 쓴다. */
    public int clampTopK(int requested) {
        return requested <= 0 ? defaultTopK : Math.min(requested, maxTopK);
    }
}
