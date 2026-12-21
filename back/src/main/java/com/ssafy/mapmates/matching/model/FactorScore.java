package com.ssafy.mapmates.matching.model;

import java.util.Map;

/**
 * 항목 하나의 점수. score 가 null 이면 비교할 정보가 없는 것이다.
 * internalFacts 는 내부 계산 근거라 REST 응답이나 LLM 입력에 그대로 넘기지 않는다 (EvidenceBuilder 가 고른다).
 */
public record FactorScore(Factor factor, Direction direction, Double score, double weight, ReasonCode reasonCode,
        Map<String, Object> internalFacts) {

    public FactorScore {
        internalFacts = Map.copyOf(internalFacts);
    }

    public boolean comparable() {
        return score != null;
    }

    /** missingSide: PREFERENCE(선호를 말하지 않음), PARTNER(상대 정보 없음), SCHEDULE(일정 정보 없음), IGNORED(사용자가 뺌). */
    public static FactorScore unknown(Factor factor, Direction direction, double weight, ReasonCode code, String missingSide) {
        return new FactorScore(factor, direction, null, weight, code, Map.of("missingSide", missingSide));
    }
}
