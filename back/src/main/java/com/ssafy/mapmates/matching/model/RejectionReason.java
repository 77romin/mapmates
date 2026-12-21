package com.ssafy.mapmates.matching.model;

/** 필수 조건에서 빠진 이유. 내부 평가와 디버깅용이며 사용자에게 그대로 보여 주지 않는다. */
public enum RejectionReason {
    POST_CLOSED,
    POST_EXPIRED,
    SELF_POST,
    MEMBER_INACTIVE,
    LOCATION_MISMATCH,
    TIME_MISMATCH,
    NO_ELIGIBLE_ITEMS,
    SLOT_FULL,
    SCHEDULE_CONFLICT,
    MIN_DURATION_NOT_MET,
    BUDGET_EXCEEDED,
    BUDGET_UNKNOWN,
    HARD_PREFERENCE_MISMATCH,
    REQUIRED_ATTRIBUTE_UNKNOWN,
    BLOCKED_RELATION,
    DUPLICATE_APPLICATION,
    INVALID_DATA
}
