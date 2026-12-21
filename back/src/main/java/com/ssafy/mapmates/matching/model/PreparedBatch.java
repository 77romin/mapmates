package com.ssafy.mapmates.matching.model;

import java.util.List;
import java.util.Map;

/** 필수 조건 필터를 거친 결과. 빠진 후보는 이유별로 센다 (후보 하나에 이유가 여러 개일 수 있다). */
public record PreparedBatch(List<PreparedCandidate> prepared, int retrievedCount, Map<RejectionReason, Integer> rejectionCounts) {
    public PreparedBatch {
        prepared = List.copyOf(prepared);
        rejectionCounts = Map.copyOf(rejectionCounts);
    }
}
