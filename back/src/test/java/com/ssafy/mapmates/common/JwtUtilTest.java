package com.ssafy.mapmates.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class JwtUtilTest {
    private static final Instant NOW = Instant.parse("2026-12-21T00:00:00Z");

    private JwtUtil at(Instant instant, String secret) {
        return new JwtUtil(secret, 60, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void 발급한_토큰에서_회원을_복원한다() {
        JwtUtil jwt = at(NOW, "secret-a");
        assertThat(jwt.parse(jwt.create(new LoginUser(7, "ADMIN")))).isEqualTo(new LoginUser(7, "ADMIN"));
    }

    @Test
    void 가입_미완료_표시는_토큰에_실려_그대로_돌아온다() {
        JwtUtil jwt = at(NOW, "secret-a");
        assertThat(jwt.parse(jwt.create(new LoginUser(7, "USER", true)))).isEqualTo(new LoginUser(7, "USER", true));
        assertThat(jwt.parse(jwt.create(new LoginUser(7, "USER"))).signupPending()).isFalse();
    }

    @Test
    void 만료_시각이_되면_거절한다() {
        String token = at(NOW, "secret-a").create(new LoginUser(7, "USER"));
        assertThat(at(NOW.plus(Duration.ofMinutes(59)), "secret-a").parse(token)).isNotNull();
        assertThat(at(NOW.plus(Duration.ofMinutes(60)), "secret-a").parse(token)).isNull();
    }

    @Test
    void 다른_비밀값으로_서명한_토큰은_거절한다() {
        String token = at(NOW, "secret-b").create(new LoginUser(7, "USER"));
        assertThat(at(NOW, "secret-a").parse(token)).isNull();
    }

    @Test
    void 내용을_바꾼_토큰은_거절한다() {
        JwtUtil jwt = at(NOW, "secret-a");
        String[] user = jwt.create(new LoginUser(7, "USER")).split("\\.");
        String[] admin = jwt.create(new LoginUser(7, "ADMIN")).split("\\.");
        assertThat(jwt.parse(user[0] + "." + admin[1] + "." + user[2])).isNull();
        assertThat(jwt.parse("not-a-token")).isNull();
    }

    @Test
    void 개발용_키는_로컬에서만_쓸_수_있다() {
        new JwtUtil(JwtUtil.DEV_SECRET, 60, "http://localhost:5173");
        new JwtUtil("server-secret", 60, "https://withyoumap.site");
        assertThatThrownBy(() -> new JwtUtil(JwtUtil.DEV_SECRET, 60, "https://withyoumap.site"))
                .isInstanceOf(IllegalStateException.class);
    }
}
