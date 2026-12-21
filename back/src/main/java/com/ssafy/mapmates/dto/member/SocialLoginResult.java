package com.ssafy.mapmates.dto.member;

/** 소셜 로그인 결과 (A9-1). 프론트로 돌려보낼 때 주소 뒤에 붙인다. */
public record SocialLoginResult(String token, boolean needsProfile, boolean needsTravelProfile) {

    @Override
    public String toString() {
        return "SocialLoginResult[needsProfile=" + needsProfile + "]";
    }
}
