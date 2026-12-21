package com.ssafy.mapmates.matching.scoring;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.ReasonCode;

/**
 * 관심사: 내가 바라는 관심사 가운데 상대가 실제로 가진 비율. |선호 ∩ 상대 실제| / |선호|
 * 방향이 있는 값이라 A→B 와 B→A 가 다를 수 있다.
 */
public final class InterestScorer implements CriterionScorer {

    @Override
    public Factor factor() {
        return Factor.INTERESTS;
    }

    @Override
    public FactorScore score(ScoringInput input) {
        double weight = input.policy().weight(Factor.INTERESTS);
        Set<Interest> preferred = input.evaluatorPreferences().preferredInterests();
        Set<Interest> actual = input.partnerProfile().actualInterests();
        if (preferred.isEmpty()) return FactorScore.unknown(Factor.INTERESTS, input.direction(), weight, ReasonCode.INTEREST_UNKNOWN, "PREFERENCE");
        if (actual == null) return FactorScore.unknown(Factor.INTERESTS, input.direction(), weight, ReasonCode.INTEREST_UNKNOWN, "PARTNER");

        List<String> common = preferred.stream().filter(actual::contains).map(Interest::name).sorted().toList();
        List<String> missing = preferred.stream().filter(i -> !actual.contains(i)).map(Interest::name).sorted().toList();
        double score = (double) common.size() / preferred.size();
        ReasonCode code = missing.isEmpty() ? ReasonCode.INTEREST_ALL
                : common.isEmpty() ? ReasonCode.INTEREST_NONE : ReasonCode.INTEREST_SOME;
        return new FactorScore(Factor.INTERESTS, input.direction(), score, weight, code,
                Map.of("commonInterests", common, "missingInterests", missing));
    }
}
