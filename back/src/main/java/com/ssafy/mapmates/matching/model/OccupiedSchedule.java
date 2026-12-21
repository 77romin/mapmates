package com.ssafy.mapmates.matching.model;

import java.time.Instant;

/** 이미 확정된 동행이 차지한 시간. */
public record OccupiedSchedule(int applicationId, int hostMemberId, int guestMemberId, int planItemId,
        Instant start, Instant end) {

    /** 반개구간 [start, end) 끼리 겹치는가. 10:00~11:00 과 11:00~12:00 은 겹치지 않는다. */
    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end);
    }
}
