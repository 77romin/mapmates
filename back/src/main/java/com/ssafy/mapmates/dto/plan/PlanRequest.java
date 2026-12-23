package com.ssafy.mapmates.dto.plan;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 일정 등록(B3)·수정(B4) 본문. 일정 항목은 통째로 보낸다.
 * 해외는 cityId 또는 countryCode와 timeZone, 국내는 areaCode(필요하면 siGunGuCode)로 여행지를 정한다.
 * 날짜와 방문 시각은 여행지 현지 기준이고, 서버가 여행지 시간대(해외는 도시의 time_zone, 국내는 Asia/Seoul)로 UTC 로 바꿔 저장한다.
 */
public record PlanRequest(
        @NotBlank(message = "여행 제목을 입력해 주세요")
        @Size(max = 100, message = "여행 제목은 100자까지 쓸 수 있어요") String title,

        Integer cityId,
        String countryCode,
        String timeZone,
        Integer areaCode,
        Integer siGunGuCode,

        @NotNull(message = "여행 시작일을 골라 주세요") LocalDate startDate,
        @NotNull(message = "여행 종료일을 골라 주세요") LocalDate endDate,
        @Pattern(regexp = "^[A-Z]{3}$", message = "통화는 KRW 처럼 대문자 3글자로 써 주세요") String currency,

        @Size(max = 1000, message = "여행 설명은 1000자까지 쓸 수 있어요") String description,

        /** 수정(B4)할 때만 보낸다. 상세(B2)에서 받은 값을 그대로 돌려준다. */
        Integer version,

        @NotNull(message = "일정 항목 목록이 필요해요")
        @Size(max = 100, message = "일정 항목은 100개까지 넣을 수 있어요") List<@Valid @NotNull PlanItemRequest> items) {
}
