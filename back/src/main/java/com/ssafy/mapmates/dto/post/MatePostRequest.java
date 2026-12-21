package com.ssafy.mapmates.dto.post;

import java.time.LocalDateTime;
import java.util.List;

import com.ssafy.mapmates.dto.match.MatchRunRequest;
import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.matching.model.Purpose;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 모집글 올리기(C3)·수정(C4) 본문.
 * publicPlanItemIds 는 모집글에 보여 줄 일정, openPlanItemIds 는 그중 함께할 사람을 받는 일정이다 (D45).
 * deadlineAt 은 여행지 현지 시각이다. 응답에서는 UTC(Z)로 준다 (컨벤션 8.4).
 */
public record MatePostRequest(
        @NotNull(message = "모집할 일정을 골라 주세요") Integer planId,
        @NotBlank(message = "모집글 제목을 입력해 주세요")
        @Size(max = 100, message = "모집글 제목은 100자까지 쓸 수 있어요") String title,
        @Size(max = 2000, message = "본문은 2000자까지 쓸 수 있어요") String content,
        @NotNull(message = "분류를 골라 주세요") MateCategory category,
        Purpose purpose,
        LocalDateTime deadlineAt,
        Gender preferredGender,
        @PositiveOrZero(message = "최대 예산은 0원 이상이에요") Integer maxBudgetKrw,
        @Valid MatchRunRequest.Soft softPreferences,
        @Size(max = 300, message = "오픈채팅 주소가 너무 길어요")
        @Pattern(regexp = "^https://\\S+$", message = "오픈채팅 주소는 https 로 시작해야 해요") String openChatUrl,
        @NotEmpty(message = "모집글에 보여 줄 일정을 하나 이상 골라 주세요") List<@NotNull Integer> publicPlanItemIds,
        @NotEmpty(message = "함께할 일정을 하나 이상 골라 주세요") List<@NotNull Integer> openPlanItemIds) {
}
