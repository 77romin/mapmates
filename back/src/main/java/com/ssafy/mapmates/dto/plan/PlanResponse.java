package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;
import java.util.List;

/** 일정 상세 (B2). 작성자 본인만 본다. createdAt 은 ISO-8601 UTC(Z) 다 (예: 2026-12-21T07:40:00Z). 항목 시각은 여행지 현지 시각이다. */
public record PlanResponse(
        int planId,
        String title,
        Integer cityId,
        String countryCode,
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
