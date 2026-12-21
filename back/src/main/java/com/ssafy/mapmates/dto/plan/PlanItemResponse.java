package com.ssafy.mapmates.dto.plan;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 일정 항목 응답. startAt, endAt 은 여행지 현지 시각이다.
 * locked 가 true 면 동행 요청에 들어간 항목이라 메모 말고는 바꾸거나 뺄 수 없다.
 */
public record PlanItemResponse(
        int planItemId,
        int dayNo,
        int seq,
        int attractionNo,
        String placeName,
        String imageUrl,
        BigDecimal lat,
        BigDecimal lng,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String activityType,
        int cost,
        boolean costKnown,
        boolean isPublic,
        boolean isOpen,
        boolean locked,
        String memo) {
}
