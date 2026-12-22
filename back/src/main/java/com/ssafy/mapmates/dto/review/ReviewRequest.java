package com.ssafy.mapmates.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 동행 평가 (F1). 다섯 항목은 1~5 점이다. */
public record ReviewRequest(
        @Size(max = 300, message = "한마디는 300자까지 쓸 수 있어요") String comment,
        @NotNull(message = "약속 점수를 골라 주세요") @Min(1) @Max(5) Integer promise,
        @NotNull(message = "매너 점수를 골라 주세요") @Min(1) @Max(5) Integer manner,
        @NotNull(message = "소통 점수를 골라 주세요") @Min(1) @Max(5) Integer communication,
        @NotNull(message = "참여 점수를 골라 주세요") @Min(1) @Max(5) Integer participation,
        @NotNull(message = "재동행 점수를 골라 주세요") @Min(1) @Max(5) Integer rejoin) {
}
