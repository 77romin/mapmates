package com.ssafy.mapmates.matching.filter;

import com.ssafy.mapmates.matching.model.FilterDecision;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;

public interface HardConstraintFilter {
    FilterDecision evaluate(MatchingContext context, MatchingCandidate candidate);
}
