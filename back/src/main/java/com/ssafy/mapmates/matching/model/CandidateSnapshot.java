package com.ssafy.mapmates.matching.model;

import java.util.List;

public record CandidateSnapshot(MatchingContext context, List<MatchingCandidate> candidates) {
    public CandidateSnapshot {
        candidates = List.copyOf(candidates);
    }
}
