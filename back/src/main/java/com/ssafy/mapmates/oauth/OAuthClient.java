package com.ssafy.mapmates.oauth;

/** 구글·카카오와 주고받는 부분. 테스트에서는 가짜로 바꾼다. */
public interface OAuthClient {
    /** 키가 설정돼 있어 쓸 수 있는 로그인인지. */
    boolean isConfigured(SocialProvider provider);

    /** 사용자를 보낼 로그인 화면 주소. */
    String authorizeUrl(SocialProvider provider, String state);

    /** 콜백으로 받은 code 로 사용자 정보를 받는다. 실패하면 OAuthException. */
    OAuthUser fetchUser(SocialProvider provider, String code);
}
