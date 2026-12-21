package com.ssafy.mapmates.dto.member;

import java.time.LocalTime;
import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 나의 여행 성향 (A7). 예산·목적·원하는 상대 조건은 여행마다 따로 받는다 (D40). */
public record TravelProfileRequest(
        Gender gender,
        @Min(value = 1900, message = "출생연도를 확인해 주세요") Integer birthYear,
        @NotNull(message = "여행 속도를 골라 주세요")
        @Min(value = 1, message = "여행 속도는 1~5로 골라 주세요")
        @Max(value = 5, message = "여행 속도는 1~5로 골라 주세요") Integer pace,
        @NotNull(message = "관심사를 골라 주세요") Set<@NotNull Interest> interests,
        LocalTime preferredStartTime,
        Boolean smoking) {
}
