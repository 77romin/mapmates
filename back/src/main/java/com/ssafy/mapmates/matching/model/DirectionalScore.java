package com.ssafy.mapmates.matching.model;

import java.util.List;

/** 한 방향의 종합 점수. coverage 는 비교할 수 있었던 항목의 가중치 합이다 (성공 확률이나 신뢰도가 아니다). */
public record DirectionalScore(Double score, double coverage, int comparableFactorCount, ScoreStatus status,
        List<FactorScore> factors) {

    public DirectionalScore {
        factors = List.copyOf(factors);
    }
}
