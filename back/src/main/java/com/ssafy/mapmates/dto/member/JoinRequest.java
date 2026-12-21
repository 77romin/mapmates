package com.ssafy.mapmates.dto.member;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record JoinRequest(
        @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않아요")
        @Size(max = 100, message = "이메일은 100자까지 쓸 수 있어요") String email,

        @NotNull(message = "비밀번호를 입력해 주세요")
        @Pattern(regexp = PASSWORD_PATTERN, message = "비밀번호는 8~20자, 영문·숫자·특수문자를 모두 넣어 주세요") String password,

        @NotNull(message = "닉네임을 입력해 주세요")
        @Pattern(regexp = NICKNAME_PATTERN, message = "닉네임은 2~12자, 한글·영문·숫자로 써 주세요") String nickname,

        @NotNull(message = "약관 동의가 필요해요") List<@Valid @NotNull AgreementRequest> agreements) {

    public static final String PASSWORD_PATTERN = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,20}$";
    public static final String NICKNAME_PATTERN = "^[가-힣A-Za-z0-9]{2,12}$";

    @Override
    public String toString() {
        return "JoinRequest[email=" + email + ", nickname=" + nickname + "]";
    }
}
