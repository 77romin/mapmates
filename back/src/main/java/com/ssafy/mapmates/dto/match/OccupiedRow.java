package com.ssafy.mapmates.dto.match;

import java.time.LocalDateTime;

import lombok.Data;

/** 이미 확정된 동행 일정 한 줄. 내부용. */
@Data
public class OccupiedRow {
    private int applicationId;
    private int hostId;
    private int guestId;
    private int planItemId;
    private LocalDateTime startAtUtc;
    private LocalDateTime endAtUtc;
}
