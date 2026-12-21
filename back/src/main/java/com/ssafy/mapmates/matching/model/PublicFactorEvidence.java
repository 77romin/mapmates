package com.ssafy.mapmates.matching.model;

import java.util.Map;

public record PublicFactorEvidence(Factor factor, Direction direction, Double score, double weight, String reasonCode,
        Map<String, Object> safeFacts) {
}
