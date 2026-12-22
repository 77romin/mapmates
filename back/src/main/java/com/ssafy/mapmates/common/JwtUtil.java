package com.ssafy.mapmates.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** HS256 JWT 발급과 검증. payload 는 회원 ID(sub), 역할(role), 만료(exp) 와 소셜 가입 미완료 표시(sp) 만 담는다. */
@Component
public class JwtUtil {
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();
    private static final String HEADER = ENC.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    private static final Pattern PAYLOAD = Pattern.compile("\\{\"sub\":(\\d+),\"role\":\"([A-Z]+)\"(,\"sp\":1)?,\"exp\":(\\d+)}");

    private final byte[] secret;
    private final long expireSeconds;
    private final Clock clock;

    /** application.properties 에 들어 있는 개발용 키. 공개 저장소에 있으니 로컬 밖에서는 쓰지 않는다. */
    static final String DEV_SECRET = "mapmates-local-dev-secret-change-me";

    @Autowired
    public JwtUtil(@Value("${mapmates.jwt.secret}") String secret,
            @Value("${mapmates.jwt.expire-minutes}") long expireMinutes,
            @Value("${mapmates.front-url}") String frontUrl) {
        this(secret, expireMinutes, Clock.systemUTC());
        // 키를 아는 사람은 role 이 ADMIN 인 토큰도 만들 수 있다. 서버에서 개발용 키로 뜨지 않게 막는다
        if (DEV_SECRET.equals(secret) && !isLocal(frontUrl)) {
            throw new IllegalStateException("서버에서는 application-private.properties 에 mapmates.jwt.secret 을 새로 정해야 한다");
        }
    }

    static boolean isLocal(String frontUrl) {
        return frontUrl != null && (frontUrl.contains("://localhost") || frontUrl.contains("://127.0.0.1"));
    }

    JwtUtil(String secret, long expireMinutes, Clock clock) {
        if (secret == null || secret.isBlank()) throw new IllegalStateException("mapmates.jwt.secret 이 비어 있다");
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expireSeconds = expireMinutes * 60;
        this.clock = clock;
    }

    public String create(LoginUser user) {
        long exp = clock.instant().getEpochSecond() + expireSeconds;
        String payload = "{\"sub\":%d,\"role\":\"%s\"%s,\"exp\":%d}".formatted(user.id(), user.role(),
                user.signupPending() ? ",\"sp\":1" : "", exp);
        String body = HEADER + "." + ENC.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return body + "." + sign(body);
    }

    /** 서명이 맞고 만료 전이면 회원 정보를, 아니면 null 을 준다. */
    public LoginUser parse(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            String body = parts[0] + "." + parts[1];
            byte[] expected = sign(body).getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, parts[2].getBytes(StandardCharsets.UTF_8))) return null;
            Matcher m = PAYLOAD.matcher(new String(DEC.decode(parts[1]), StandardCharsets.UTF_8));
            if (!m.matches()) return null;
            if (Long.parseLong(m.group(4)) <= clock.instant().getEpochSecond()) return null;
            return new LoginUser(Integer.parseInt(m.group(1)), m.group(2), m.group(3) != null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENC.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
