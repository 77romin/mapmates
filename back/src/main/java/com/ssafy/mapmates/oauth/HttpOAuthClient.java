package com.ssafy.mapmates.oauth;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** 인가 코드 방식으로 구글·카카오에서 사용자 정보를 받는다. 토큰과 키는 로그에 남기지 않는다. */
@Component
public class HttpOAuthClient implements OAuthClient {
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final String redirectBase;
    private final Map<SocialProvider, String[]> keys;

    public HttpOAuthClient(@Value("${mapmates.oauth.redirect-base}") String redirectBase,
            @Value("${mapmates.oauth.google.client-id:}") String googleId,
            @Value("${mapmates.oauth.google.client-secret:}") String googleSecret,
            @Value("${mapmates.oauth.kakao.client-id:}") String kakaoId,
            @Value("${mapmates.oauth.kakao.client-secret:}") String kakaoSecret) {
        this.redirectBase = redirectBase.replaceAll("/+$", "");
        this.keys = Map.of(SocialProvider.GOOGLE, new String[] { googleId.strip(), googleSecret.strip() },
                SocialProvider.KAKAO, new String[] { kakaoId.strip(), kakaoSecret.strip() });
    }

    @Override
    public boolean isConfigured(SocialProvider provider) {
        return !keys.get(provider)[0].isEmpty();
    }

    @Override
    public String authorizeUrl(SocialProvider provider, String state) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("client_id", keys.get(provider)[0]);
        q.put("redirect_uri", redirectUri(provider));
        q.put("response_type", "code");
        if (provider == SocialProvider.GOOGLE) q.put("scope", "openid email");
        q.put("state", state);
        String base = provider == SocialProvider.GOOGLE ? "https://accounts.google.com/o/oauth2/v2/auth"
                : "https://kauth.kakao.com/oauth/authorize";
        return base + "?" + form(q);
    }

    @Override
    public OAuthUser fetchUser(SocialProvider provider, String code) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("grant_type", "authorization_code");
        q.put("code", code);
        q.put("client_id", keys.get(provider)[0]);
        if (!keys.get(provider)[1].isEmpty()) q.put("client_secret", keys.get(provider)[1]);
        q.put("redirect_uri", redirectUri(provider));

        boolean google = provider == SocialProvider.GOOGLE;
        Map<String, Object> token = send(HttpRequest
                .newBuilder(URI.create(google ? "https://oauth2.googleapis.com/token" : "https://kauth.kakao.com/oauth/token"))
                .header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(form(q))), provider + " 토큰");
        if (!(token.get("access_token") instanceof String accessToken)) {
            throw new OAuthException(provider + " 토큰 응답에 access_token 이 없다");
        }

        Map<String, Object> info = send(HttpRequest
                .newBuilder(URI.create(google ? "https://openidconnect.googleapis.com/v1/userinfo" : "https://kapi.kakao.com/v2/user/me"))
                .header("Authorization", "Bearer " + accessToken).GET(), provider + " 사용자 정보");
        return google ? googleUser(info) : kakaoUser(info);
    }

    private static OAuthUser googleUser(Map<String, Object> info) {
        if (!(info.get("sub") instanceof String sub) || sub.isBlank()) throw new OAuthException("GOOGLE 사용자 정보에 sub 가 없다");
        return new OAuthUser(sub, info.get("email") instanceof String e ? e : null, Boolean.TRUE.equals(info.get("email_verified")));
    }

    private static OAuthUser kakaoUser(Map<String, Object> info) {
        if (!(info.get("id") instanceof Number id)) throw new OAuthException("KAKAO 사용자 정보에 id 가 없다");
        String email = null;
        boolean verified = false;
        if (info.get("kakao_account") instanceof Map<?, ?> account) {
            if (account.get("email") instanceof String e) email = e;
            verified = Boolean.TRUE.equals(account.get("is_email_valid")) && Boolean.TRUE.equals(account.get("is_email_verified"));
        }
        return new OAuthUser(String.valueOf(id.longValue()), email, verified);
    }

    private String redirectUri(SocialProvider provider) {
        return redirectBase + "/api/auth/oauth2/" + provider.path() + "/callback";
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> send(HttpRequest.Builder request, String what) {
        try {
            HttpResponse<String> res = http.send(request.timeout(TIMEOUT).header("Accept", "application/json").build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            // 응답 본문에는 토큰이 들어 있을 수 있어 상태 코드만 남긴다
            if (res.statusCode() / 100 != 2) throw new OAuthException(what + " 요청이 " + res.statusCode() + " 로 실패했다");
            return mapper.readValue(res.body(), Map.class);
        } catch (IOException | JacksonException e) {
            throw new OAuthException(what + " 요청에 실패했다", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OAuthException(what + " 요청이 중단됐다", e);
        }
    }

    private static String form(Map<String, String> params) {
        return params.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}
