package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;
import java.util.List;

/** 일정 상세 (B2). 작성자 본인만 본다. createdAt 은 여행지 시간대의 시각이다 (예: 2026-12-21T16:40+09:00). */
public record PlanResponse(
        int planId,
        String title,
        Integer cityId,
        Integer areaCode,
        Integer siGunGuCode,
        LocalDate startDate,
        LocalDate endDate,
        String timeZone,
        String currency,
        String description,
        int version,
        Integer postId,
        String createdAt,
        List<PlanItemResponse> items) {
}
