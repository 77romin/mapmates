package com.ssafy.mapmates.oauth;

/** 구글·카카오와 주고받다가 실패했다. 사용자에게는 OAUTH_FAILED 로만 알린다. */
public class OAuthException extends RuntimeException {
    public OAuthException(String message) {
        super(message);
    }

    public OAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
