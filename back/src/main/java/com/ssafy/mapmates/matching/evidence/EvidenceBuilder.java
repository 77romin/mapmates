package com.ssafy.mapmates.matching.evidence;

import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingEvidence;
import com.ssafy.mapmates.matching.model.ScoredCandidate;

public interface EvidenceBuilder {
    MatchingEvidence build(MatchingContext context, ScoredCandidate candidate);
}
