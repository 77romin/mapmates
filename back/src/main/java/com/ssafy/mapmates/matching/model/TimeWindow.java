package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.time.ZoneId;

/** 함께할 수 있는 시간. 시작은 포함하고 끝은 포함하지 않는다 [start, end). */
public record TimeWindow(Instant start, Instant end, ZoneId timeZone) {
    public TimeWindow {
        if (start == null || end == null || !end.isAfter(start)) throw new IllegalArgumentException("Invalid time window");
    }

    /** 일정 전체가 이 시간 안에 들어오는가. 일부만 겹치는 일정은 고르지 않는다. */
    public boolean contains(Instant itemStart, Instant itemEnd) {
        return !itemStart.isBefore(start) && !itemEnd.isAfter(end);
    }
}
