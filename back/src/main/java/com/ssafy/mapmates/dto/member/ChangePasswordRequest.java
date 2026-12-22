package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 비밀번호 변경·설정 (A13). 소셜 가입자가 처음 정할 때는 currentPassword 를 비운다. */
public record ChangePasswordRequest(
        String currentPassword,
        @NotBlank(message = "새 비밀번호를 입력해 주세요")
        @Pattern(regexp = JoinRequest.PASSWORD_PATTERN, message = "비밀번호는 8~20자, 영문·숫자·특수문자를 모두 넣어 주세요") String newPassword) {
}
