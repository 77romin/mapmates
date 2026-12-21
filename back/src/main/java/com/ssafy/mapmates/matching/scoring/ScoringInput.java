package com.ssafy.mapmates.matching.scoring;

import java.util.Set;

import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TravelProfile;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;

/** 평가하는 쪽의 선호와 평가받는 쪽의 실제 성향, 그리고 함께할 일정. */
public record ScoringInput(
        SoftPreferences evaluatorPreferences,
        TravelProfile partnerProfile,
        PreparedCandidate sharedSchedule,
        Direction direction,
        MatchingPolicy policy,
        Set<Factor> ignoredFactors) {

    public ScoringInput {
        ignoredFactors = ignoredFactors == null ? Set.of() : Set.copyOf(ignoredFactors);
    }
}
