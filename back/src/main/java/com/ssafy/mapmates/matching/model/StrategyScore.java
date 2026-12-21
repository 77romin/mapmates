package com.ssafy.mapmates.matching.model;

public record StrategyScore(AlgorithmType algorithm, Double rankingScore, DirectionalScore scoreAB,
        DirectionalScore scoreBA, double rankingCoverage, ScoreStatus status) {
}
