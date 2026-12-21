package com.ssafy.mapmates.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {
    @Test
    void 같은_비밀번호만_통과한다() {
        String stored = PasswordUtil.hash("Trip2026!");
        assertThat(PasswordUtil.matches("Trip2026!", stored)).isTrue();
        assertThat(PasswordUtil.matches("Trip2026?", stored)).isFalse();
    }

    @Test
    void 같은_비밀번호도_해시는_매번_다르다() {
        assertThat(PasswordUtil.hash("Trip2026!")).isNotEqualTo(PasswordUtil.hash("Trip2026!"));
    }

    @Test
    void 저장값이_없거나_깨졌으면_통과시키지_않는다() {
        assertThat(PasswordUtil.matches("Trip2026!", null)).isFalse();
        assertThat(PasswordUtil.matches("Trip2026!", "")).isFalse();
        assertThat(PasswordUtil.matches("Trip2026!", "salt-only")).isFalse();
        assertThat(PasswordUtil.matches("Trip2026!", "%%%:%%%")).isFalse();
    }
}
