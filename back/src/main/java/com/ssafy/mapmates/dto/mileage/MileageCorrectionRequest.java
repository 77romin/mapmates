package com.ssafy.mapmates.dto.mileage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 마일리지 정정 (H8). amount 는 더하면 양수, 빼면 음수다. 이유는 꼭 남긴다 (D59). */
public record MileageCorrectionRequest(
        @NotNull(message = "회원을 골라 주세요") Integer memberId,
        Integer applicationId,
        @NotNull(message = "정정할 마일리지를 입력해 주세요") Integer amount,
        @NotBlank(message = "정정 이유를 입력해 주세요") @Size(max = 200, message = "이유는 200자까지 쓸 수 있어요") String reason) {
}
