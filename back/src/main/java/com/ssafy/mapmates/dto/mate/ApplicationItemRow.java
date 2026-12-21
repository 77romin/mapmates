package com.ssafy.mapmates.dto.mate;

import java.time.LocalDateTime;

import lombok.Data;

/** 요청에서 고른 일정 한 건. 내부용. */
@Data
public class ApplicationItemRow {
    private int applicationId;
    private int planItemId;
    private String placeName;
    private LocalDateTime startAtUtc;
    private LocalDateTime endAtUtc;
    private String timeZone;
}
