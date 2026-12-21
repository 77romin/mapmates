package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

/** 내 일정 목록 조회 결과 한 줄. 내부용. */
@Data
public class PlanSummaryRow {
    private int id;
    private String title;
    private Integer cityId;
    private Integer areaCode;
    private LocalDate startDate;
    private LocalDate endDate;
    private int itemCount;
    private Integer postId;
    private LocalDateTime createdAtUtc;
}
