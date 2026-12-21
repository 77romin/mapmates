package com.ssafy.mapmates.dto.match;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.Purpose;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 확인한 조건으로 검색·추천 (E2). criteria 는 설계서 4.2 MatchingCriteria 와 같은 모양이다.
 * runId 는 문장에서 조건을 뽑았을 때(E1)만 있다. 폼으로만 검색하면 비운다.
 */
public record MatchRunRequest(
        Integer runId,
        @NotNull(message = "검색 조건이 필요해요") @Valid Criteria criteria,
        @Min(value = 1, message = "size 는 1~50 이에요") @Max(value = 50, message = "size 는 1~50 이에요") Integer size) {

    public record Criteria(
            @NotEmpty(message = "여행지를 골라 주세요") List<@Valid @NotNull Place> destinations,
            @NotEmpty(message = "여행 기간을 알려 주세요") List<@Valid @NotNull Window> availableWindows,
            Purpose declaredPurpose,
            @Valid Hard hardConstraints,
            @Valid Soft softPreferences,
            List<String> unresolvedFields,
            boolean confirmed) {
    }

    public record Place(
            @NotBlank(message = "국가 코드가 필요해요") @Size(min = 2, max = 2, message = "국가 코드는 2글자예요") String countryCode,
            Integer cityId, Integer areaCode, Integer siGunGuCode) {
    }

    /** start, end 는 시간대가 붙은 시각이다. 예: 2026-12-28T00:00:00+09:00 */
    public record Window(
            @NotNull(message = "기간의 시작이 필요해요") OffsetDateTime start,
            @NotNull(message = "기간의 끝이 필요해요") OffsetDateTime end,
            String timeZone) {
    }

    public record Hard(
            @PositiveOrZero(message = "최대 예산을 확인해 주세요") Long maxBudgetKrw,
            @PositiveOrZero(message = "최소 동행 시간을 확인해 주세요") Integer minSharedMinutes,
            Set<Gender> allowedPartnerGenders,
            Set<Purpose> allowedPartnerPurposes,
            Set<Interest> requiredPartnerInterests,
            @Min(value = 14, message = "나이 조건을 확인해 주세요") Integer minPartnerAge,
            @Max(value = 120, message = "나이 조건을 확인해 주세요") Integer maxPartnerAge,
            Set<Boolean> allowedPartnerSmoking) {
    }

    public record Soft(
            @Min(value = 1, message = "여행 속도는 1~5 예요") @Max(value = 5, message = "여행 속도는 1~5 예요") Integer preferredPace,
            @Valid Budget preferredBudget,
            Set<Interest> preferredInterests,
            LocalTime preferredStartTime) {
    }

    public record Budget(
            @PositiveOrZero(message = "선호 예산을 확인해 주세요") Long minKrw,
            @PositiveOrZero(message = "선호 예산을 확인해 주세요") Long maxKrw) {
    }
}
