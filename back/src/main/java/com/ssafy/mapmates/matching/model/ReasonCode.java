package com.ssafy.mapmates.matching.model;

/** 항목별 점수의 이유 코드 14개. 추천 이유 설명(LLM)이 이 코드로 문장을 고른다. */
public enum ReasonCode {
    PACE_MATCH(Kind.MATCH), PACE_DIFF(Kind.DIFFERENCE), PACE_UNKNOWN(Kind.UNKNOWN),
    BUDGET_IN_RANGE(Kind.MATCH), BUDGET_OVER(Kind.DIFFERENCE), BUDGET_UNDER(Kind.DIFFERENCE), BUDGET_UNKNOWN(Kind.UNKNOWN),
    INTEREST_ALL(Kind.MATCH), INTEREST_SOME(Kind.MATCH), INTEREST_NONE(Kind.DIFFERENCE), INTEREST_UNKNOWN(Kind.UNKNOWN),
    START_TIME_MATCH(Kind.MATCH), START_TIME_DIFF(Kind.DIFFERENCE), START_TIME_UNKNOWN(Kind.UNKNOWN);

    public enum Kind {
        MATCH, DIFFERENCE, UNKNOWN
    }

    private final Kind kind;

    ReasonCode(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
