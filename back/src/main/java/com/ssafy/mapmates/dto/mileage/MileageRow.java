package com.ssafy.mapmates.dto.mileage;

import java.time.LocalDateTime;

import lombok.Data;

/** 마일리지 이력의 한 줄. 내부용. */
@Data
public class MileageRow {
    private int ledgerId;
    private int memberId;
    private String nickname;
    private Integer applicationId;
    private String eventType;
    private int amount;
    private String reason;
    private LocalDateTime createdAtUtc;
}
