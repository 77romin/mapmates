package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;

/** 내 일정 목록의 한 줄 (B1). */
public record PlanSummaryResponse(
        int planId,
        String title,
        Integer cityId,
        Integer areaCode,
        LocalDate startDate,
        LocalDate endDate,
        int itemCount,
        Integer postId,
        String createdAt) {
}
