package com.ssafy.mapmates.dto.application;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 동행 요청 (D1). 모집글의 공개 일정 가운데 함께할 것을 고른다.
 * matchResultId 는 추천 결과에서 왔을 때만 보낸다.
 */
public record ApplyRequest(
        @NotEmpty(message = "함께할 일정을 하나 이상 골라 주세요") List<@NotNull Integer> planItemIds,
        Integer matchResultId,
        @Size(max = 500, message = "하고 싶은 말은 500자까지 쓸 수 있어요") String message) {
}
