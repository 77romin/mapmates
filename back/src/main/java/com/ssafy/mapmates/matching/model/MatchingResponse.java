package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 엔진의 실행 결과. 공개 REST 응답은 필요한 필드만 골라 따로 만든다. */
public record MatchingResponse(
        List<MatchingResult> results,
        AlgorithmType algorithm,
        String policyVersion,
        Instant snapshotAt,
        int retrievedCandidateCount,
        int eligibleCandidateCount,
        Map<RejectionReason, Integer> rejectionCounts) {
}
