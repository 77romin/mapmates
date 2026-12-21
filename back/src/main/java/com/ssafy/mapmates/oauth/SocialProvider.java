package com.ssafy.mapmates.oauth;

import java.util.Locale;

public enum SocialProvider {
    GOOGLE, KAKAO;

    /** 주소의 {provider} 값. 모르는 값이면 null. */
    public static SocialProvider fromPath(String value) {
        for (SocialProvider p : values()) {
            if (p.path().equals(value)) return p;
        }
        return null;
    }

    public String path() {
        return name().toLowerCase(Locale.ROOT);
    }
}
