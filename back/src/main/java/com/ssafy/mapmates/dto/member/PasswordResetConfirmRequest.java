package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 링크로 새 비밀번호 저장 (A15) */
public record PasswordResetConfirmRequest(
        @NotBlank String token,
        @NotBlank(message = "새 비밀번호를 입력해 주세요")
        @Pattern(regexp = JoinRequest.PASSWORD_PATTERN, message = "비밀번호는 8~20자, 영문·숫자·특수문자를 모두 넣어 주세요") String newPassword) {
}
