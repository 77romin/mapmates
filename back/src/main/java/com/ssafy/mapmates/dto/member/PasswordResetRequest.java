package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** 비밀번호 찾기 링크 보내기 (A14) */
public record PasswordResetRequest(
        @NotBlank(message = "이메일을 입력해 주세요") @Email(message = "이메일 형식을 확인해 주세요") String email) {
}
