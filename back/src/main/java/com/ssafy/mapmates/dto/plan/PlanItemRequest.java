package com.ssafy.mapmates.dto.plan;

import java.time.LocalDateTime;
import java.math.BigDecimal;

import com.ssafy.mapmates.dto.member.Interest;

import jakarta.validation.constraints.Min;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 일정 항목 하나. id 가 있으면 기존 항목을 고치고, 없으면 새로 만든다 (B4).
 * startAt, endAt 은 여행지 현지 시각이다 (예: 2026-12-28T11:00). dayNo 는 서버가 날짜로 다시 계산한다.
 */
public record PlanItemRequest(
        Integer id,
        Integer dayNo,
        @NotNull(message = "방문 순서가 필요해요") @Min(value = 0, message = "방문 순서는 0 이상이에요") Integer seq,
        Integer attractionNo,
        @Valid Pin pin,
        @NotNull(message = "방문 시작 시각을 입력해 주세요") LocalDateTime startAt,
        @NotNull(message = "방문 종료 시각을 입력해 주세요") LocalDateTime endAt,
        Interest activityType,
        @Min(value = 0, message = "예상 비용은 0 이상이에요") Integer cost,
        Boolean costKnown,
        Boolean isPublic,
        @Size(max = 500, message = "메모는 500자까지 쓸 수 있어요") String memo) {
    public record Pin(@NotBlank @Size(max = 150) String title,
            @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng) {}
}
