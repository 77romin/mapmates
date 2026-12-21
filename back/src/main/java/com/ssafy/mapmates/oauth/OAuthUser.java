package com.ssafy.mapmates.oauth;

/** 구글·카카오가 알려 준 사용자. 이메일은 없을 수 있다. */
public record OAuthUser(String providerUserId, String email, boolean emailVerified) {

    @Override
    public String toString() {
        return "OAuthUser[providerUserId=" + providerUserId + "]";
    }
}
