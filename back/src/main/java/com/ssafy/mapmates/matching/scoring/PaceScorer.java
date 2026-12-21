package com.ssafy.mapmates.matching.scoring;

import java.util.Map;

import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.ReasonCode;

/** 여행 속도: 1 - |선호 속도 - 상대의 실제 속도| / 4 */
public final class PaceScorer implements CriterionScorer {
    /** 이 차이까지는 맞는다고 설명한다. */
    private static final int MATCH_MAX_DIFFERENCE = 1;

    @Override
    public Factor factor() {
        return Factor.PACE;
    }

    @Override
    public FactorScore score(ScoringInput input) {
        double weight = input.policy().weight(Factor.PACE);
        Integer preferred = input.evaluatorPreferences().preferredPace();
        Integer actual = input.partnerProfile().actualPace();
        if (preferred == null) return FactorScore.unknown(Factor.PACE, input.direction(), weight, ReasonCode.PACE_UNKNOWN, "PREFERENCE");
        if (actual == null) return FactorScore.unknown(Factor.PACE, input.direction(), weight, ReasonCode.PACE_UNKNOWN, "PARTNER");

        int difference = Math.abs(preferred - actual);
        double score = 1.0 - difference / 4.0;
        ReasonCode code = difference <= MATCH_MAX_DIFFERENCE ? ReasonCode.PACE_MATCH : ReasonCode.PACE_DIFF;
        return new FactorScore(Factor.PACE, input.direction(), score, weight, code,
                Map.of("paceDifference", difference, "preferredPace", preferred, "actualPace", actual));
    }
}
