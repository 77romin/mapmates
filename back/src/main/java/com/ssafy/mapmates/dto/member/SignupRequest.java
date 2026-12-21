package com.ssafy.mapmates.dto.member;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 소셜 가입 마무리 (A17). 성별·출생연도는 비워 둘 수 있고 여행 성향(A7)에서 다시 받는다. */
public record SignupRequest(
        @NotNull(message = "닉네임을 입력해 주세요")
        @Pattern(regexp = JoinRequest.NICKNAME_PATTERN, message = "닉네임은 2~12자, 한글·영문·숫자로 써 주세요") String nickname,
        Gender gender,
        @Min(value = 1900, message = "출생연도를 확인해 주세요") Integer birthYear,
        @NotNull(message = "약관 동의가 필요해요") List<@Valid @NotNull AgreementRequest> agreements) {
}
