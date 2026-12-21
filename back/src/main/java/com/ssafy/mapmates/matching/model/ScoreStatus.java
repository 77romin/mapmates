package com.ssafy.mapmates.matching.model;

public enum ScoreStatus {
    SCORED,
    /** 비교할 수 있는 항목이 모자라 점수를 내지 않는다. 0점과 다르다. */
    INSUFFICIENT_DATA,
    NOT_APPLICABLE
}
