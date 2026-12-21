package com.ssafy.mapmates.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class OAuthUnitTest {
    private static final Instant NOW = Instant.parse("2026-12-21T00:00:00Z");

    private OAuthState stateAt(Instant instant, String secret) {
        return new OAuthState(secret, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void state는_쿠키와_같고_서명이_맞고_10분_안일_때만_통과한다() {
        OAuthState state = stateAt(NOW, "secret-a");
        String issued = state.issue();
        assertThat(state.isValid(issued, issued)).isTrue();
        assertThat(state.issue()).isNotEqualTo(issued);

        assertThat(state.isValid(issued, null)).isFalse();
        assertThat(state.isValid(null, issued)).isFalse();
        assertThat(state.isValid(issued, state.issue())).isFalse();
        assertThat(stateAt(NOW, "secret-b").isValid(issued, issued)).isFalse();
        assertThat(stateAt(NOW.plus(Duration.ofSeconds(599)), "secret-a").isValid(issued, issued)).isTrue();
        assertThat(stateAt(NOW.plus(Duration.ofSeconds(600)), "secret-a").isValid(issued, issued)).isFalse();

        // 만료 시각을 늘려 쓴 값
        String[] parts = issued.split("\\.");
        String forged = parts[0] + ".9999999999." + parts[2];
        assertThat(state.isValid(forged, forged)).isFalse();
        assertThat(state.isValid("not-a-state", "not-a-state")).isFalse();
    }

    @Test
    void 키가_있는_로그인만_켜지고_로그인_화면_주소에_콜백과_state를_싣는다() {
        HttpOAuthClient client = new HttpOAuthClient("https://api.example.com/", "google-id", "google-secret", " ", "");
        assertThat(client.isConfigured(SocialProvider.GOOGLE)).isTrue();
        assertThat(client.isConfigured(SocialProvider.KAKAO)).isFalse();

        String url = client.authorizeUrl(SocialProvider.GOOGLE, "a.b.c");
        assertThat(url).startsWith("https://accounts.google.com/o/oauth2/v2/auth?")
                .contains("client_id=google-id").contains("response_type=code").contains("scope=openid+email")
                .contains("redirect_uri=https%3A%2F%2Fapi.example.com%2Fapi%2Fauth%2Foauth2%2Fgoogle%2Fcallback")
                .contains("state=a.b.c").doesNotContain("google-secret");

        HttpOAuthClient kakao = new HttpOAuthClient("http://localhost:8080", "", "", "kakao-id", "");
        assertThat(kakao.authorizeUrl(SocialProvider.KAKAO, "s")).startsWith("https://kauth.kakao.com/oauth/authorize?")
                .contains("client_id=kakao-id")
                .contains("redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fauth%2Foauth2%2Fkakao%2Fcallback");
    }

    @Test
    void 주소의_provider는_소문자_이름만_받는다() {
        assertThat(SocialProvider.fromPath("google")).isEqualTo(SocialProvider.GOOGLE);
        assertThat(SocialProvider.fromPath("kakao")).isEqualTo(SocialProvider.KAKAO);
        assertThat(SocialProvider.fromPath("GOOGLE")).isNull();
        assertThat(SocialProvider.fromPath("naver")).isNull();
    }
}
