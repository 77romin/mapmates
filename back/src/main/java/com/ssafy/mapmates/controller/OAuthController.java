package com.ssafy.mapmates.controller;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dto.member.SocialLoginResult;
import com.ssafy.mapmates.oauth.OAuthClient;
import com.ssafy.mapmates.oauth.OAuthException;
import com.ssafy.mapmates.oauth.OAuthState;
import com.ssafy.mapmates.oauth.SocialProvider;
import com.ssafy.mapmates.service.SocialLoginService;

import lombok.extern.slf4j.Slf4j;

/**
 * 구글·카카오 로그인 (A9, A9-1). 브라우저가 주소로 직접 들어오는 곳이라 JSON 이 아니라 302 로 답한다.
 * 실패해도 프론트의 /oauth/callback 으로 돌려보내고, 이유는 #error=코드 로 알려 준다.
 */
@RestController
@RequestMapping("/api/auth/oauth2")
@Slf4j
public class OAuthController {
    private static final String STATE_COOKIE = "oauth_state";
    private static final String COOKIE_PATH = "/api/auth/oauth2";

    private final OAuthClient oauthClient;
    private final OAuthState oauthState;
    private final SocialLoginService socialLoginService;
    private final String frontCallback;
    private final boolean secureCookie;

    public OAuthController(OAuthClient oauthClient, OAuthState oauthState, SocialLoginService socialLoginService,
            @Value("${mapmates.front-url}") String frontUrl,
            @Value("${mapmates.oauth.redirect-base}") String redirectBase) {
        this.oauthClient = oauthClient;
        this.oauthState = oauthState;
        this.socialLoginService = socialLoginService;
        this.frontCallback = frontUrl.replaceAll("/+$", "") + "/oauth/callback";
        this.secureCookie = redirectBase.startsWith("https://");
    }

    /** A9. 로그인 화면으로 보낸다. */
    @GetMapping("/{provider}")
    public ResponseEntity<Void> start(@PathVariable String provider) {
        SocialProvider p = SocialProvider.fromPath(provider);
        if (p == null) return fail(ErrorCode.OAUTH_PROVIDER_UNSUPPORTED);
        if (!oauthClient.isConfigured(p)) return fail(ErrorCode.OAUTH_NOT_CONFIGURED);
        String state = oauthState.issue();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, stateCookie(state, OAuthState.TTL_SECONDS))
                .location(URI.create(oauthClient.authorizeUrl(p, state))).build();
    }

    /** A9-1. code 로 로그인하고 토큰을 주소의 # 뒤에 붙여 프론트로 보낸다. # 뒤는 서버 로그에 남지 않는다. */
    @GetMapping("/{provider}/callback")
    public ResponseEntity<Void> callback(@PathVariable String provider,
            @RequestParam(required = false) String code, @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(name = STATE_COOKIE, required = false) String cookieState) {
        SocialProvider p = SocialProvider.fromPath(provider);
        if (p == null) return fail(ErrorCode.OAUTH_PROVIDER_UNSUPPORTED);
        if (!oauthClient.isConfigured(p)) return fail(ErrorCode.OAUTH_NOT_CONFIGURED);
        if (!oauthState.isValid(state, cookieState)) return fail(ErrorCode.OAUTH_STATE_INVALID);
        if (error != null || code == null || code.isBlank()) return fail(ErrorCode.OAUTH_CANCELLED);
        try {
            SocialLoginResult result = socialLoginService.login(p, code);
            return redirect("token=" + enc(result.token()) + "&needsProfile=" + result.needsProfile()
                    + "&needsTravelProfile=" + result.needsTravelProfile());
        } catch (ApiException e) {
            return fail(e.code());
        } catch (OAuthException e) {
            log.warn("소셜 로그인 실패: {}", e.getMessage());
            return fail(ErrorCode.OAUTH_FAILED);
        }
    }

    private ResponseEntity<Void> fail(ErrorCode code) {
        return redirect("error=" + code.name());
    }

    /** 어느 쪽으로 끝나든 state 쿠키는 지운다. */
    private ResponseEntity<Void> redirect(String fragment) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, stateCookie("", 0))
                .location(URI.create(frontCallback + "#" + fragment)).build();
    }

    private String stateCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(STATE_COOKIE, value).httpOnly(true).secure(secureCookie).sameSite("Lax")
                .path(COOKIE_PATH).maxAge(maxAgeSeconds).build().toString();
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
