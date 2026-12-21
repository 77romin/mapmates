package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateMeRequest(
        @NotNull(message = "닉네임을 입력해 주세요")
        @Pattern(regexp = JoinRequest.NICKNAME_PATTERN, message = "닉네임은 2~12자, 한글·영문·숫자로 써 주세요") String nickname,
        @Size(max = 300, message = "자기소개는 300자까지 쓸 수 있어요") String aboutMe) {
}
