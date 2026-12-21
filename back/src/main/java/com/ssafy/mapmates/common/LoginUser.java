package com.ssafy.mapmates.common;

/**
 * 토큰에서 복원한 로그인 회원.
 * signupPending 은 소셜 가입을 마무리하기 전에 받은 토큰이라는 표시다. 이 표시가 있을 때만 DB 로 가입 상태를 다시 본다.
 */
public record LoginUser(int id, String role, boolean signupPending) {
    public LoginUser(int id, String role) {
        this(id, role, false);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
