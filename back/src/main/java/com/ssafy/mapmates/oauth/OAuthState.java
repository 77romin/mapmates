package com.ssafy.mapmates.oauth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 소셜 로그인의 state 값. 다른 사이트가 남의 콜백을 대신 부르지 못하게 한다.
 * 서버가 서명해 10분만 유효하고, 같은 값을 쿠키에도 넣어 로그인을 시작한 브라우저인지 본다.
 */
@Component
public class OAuthState {
    public static final long TTL_SECONDS = 600;
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();

    private final byte[] secret;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public OAuthState(@Value("${mapmates.jwt.secret}") String secret) {
        this(secret, Clock.systemUTC());
    }

    OAuthState(String secret, Clock clock) {
        this.secret = ("oauth-state:" + secret).getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public String issue() {
        byte[] nonce = new byte[16];
        random.nextBytes(nonce);
        String body = ENC.encodeToString(nonce) + "." + (clock.instant().getEpochSecond() + TTL_SECONDS);
        return body + "." + sign(body);
    }

    /** 서명이 맞고, 만료 전이고, 쿠키의 값과 같아야 한다. */
    public boolean isValid(String state, String cookieState) {
        if (state == null || cookieState == null) return false;
        if (!MessageDigest.isEqual(state.getBytes(StandardCharsets.UTF_8), cookieState.getBytes(StandardCharsets.UTF_8))) return false;
        String[] parts = state.split("\\.");
        if (parts.length != 3) return false;
        String body = parts[0] + "." + parts[1];
        if (!MessageDigest.isEqual(sign(body).getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) return false;
        try {
            return Long.parseLong(parts[1]) > clock.instant().getEpochSecond();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENC.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
