package com.ssafy.mapmates.common;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 비밀번호 찾기 링크의 토큰 (A14, A15). 테이블 없이 서명으로 만든다.
 * 형식: base64url("회원ID:만료초") + "." + HMAC(회원ID:만료초:지금 password_hash).
 * 비밀번호를 바꾸면 password_hash 가 달라져 같은 링크는 다시 쓸 수 없다.
 */
@Component
public class PasswordResetToken {
    public static final Duration TTL = Duration.ofMinutes(30);
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    private final byte[] secret;
    private final Clock clock;

    @Autowired
    public PasswordResetToken(@Value("${mapmates.jwt.secret}") String secret) {
        this(secret, Clock.systemUTC());
    }

    PasswordResetToken(String secret, Clock clock) {
        // 로그인 토큰과 같은 키를 쓰되, 앞에 용도를 붙여 서로 바꿔 쓸 수 없게 한다
        this.secret = ("password-reset:" + secret).getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public String create(int memberId, String passwordHash) {
        String body = memberId + ":" + (clock.instant().getEpochSecond() + TTL.toSeconds());
        return ENC.encodeToString(body.getBytes(StandardCharsets.UTF_8)) + "." + sign(body, passwordHash);
    }

    /** 토큰 안의 회원 ID. 형식이 틀리거나 만료됐으면 null. 서명은 verify 로 따로 본다. */
    public Integer memberId(String token) {
        String body = body(token);
        if (body == null) return null;
        String[] p = body.split(":");
        try {
            if (Long.parseLong(p[1]) <= clock.instant().getEpochSecond()) return null;
            return Integer.parseInt(p[0]);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 지금 비밀번호 해시로 서명이 맞는지 본다. */
    public boolean verify(String token, String passwordHash) {
        String body = body(token);
        if (body == null || passwordHash == null) return false;
        String sig = token.substring(token.indexOf('.') + 1);
        return MessageDigest.isEqual(sign(body, passwordHash).getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8));
    }

    private static String body(String token) {
        if (token == null) return null;
        int dot = token.indexOf('.');
        if (dot <= 0) return null;
        try {
            String body = new String(DEC.decode(token.substring(0, dot)), StandardCharsets.UTF_8);
            return body.matches("\\d+:\\d+") ? body : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String sign(String body, String passwordHash) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENC.encodeToString(mac.doFinal((body + ":" + passwordHash).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
