package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailCheckRequest(
        @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않아요")
        @Size(max = 100, message = "이메일은 100자까지 쓸 수 있어요") String email) {
}
