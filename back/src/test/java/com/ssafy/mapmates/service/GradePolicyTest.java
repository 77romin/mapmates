package com.ssafy.mapmates.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class GradePolicyTest {

    @Test
    void 평가_점수는_가중치를_곱해_20에서_100_사이로_만든다() {
        assertThat(GradePolicy.score(5, 5, 5, 5, 5)).isEqualTo(100);
        assertThat(GradePolicy.score(1, 1, 1, 1, 1)).isEqualTo(20);
        assertThat(GradePolicy.score(5, 5, 4, 4, 5)).isEqualTo(94);
        // 약속·매너가 참여·재동행보다 세 배 무겁다
        assertThat(GradePolicy.score(5, 1, 1, 1, 1)).isEqualTo(44);
        assertThat(GradePolicy.score(1, 1, 1, 5, 1)).isEqualTo(28);
    }

    @Test
    void 보정_점수는_평가가_적을_때_70점_쪽으로_당긴다() {
        assertThat(GradePolicy.adjusted(0, 0)).isNull();
        assertThat(GradePolicy.average(0, 0)).isNull();
        assertThat(GradePolicy.adjusted(1, 100)).isEqualByComparingTo("75");
        assertThat(GradePolicy.adjusted(1, 20)).isEqualByComparingTo("61.67");
        assertThat(GradePolicy.adjusted(20, 2000)).isEqualByComparingTo("94");
        assertThat(GradePolicy.average(3, 250)).isEqualByComparingTo("83.33");
    }

    @Test
    void 등급은_평가_건수와_보정_점수를_함께_본다() {
        assertThat(GradePolicy.grade(0, null)).isEqualTo("BEGINNER");
        assertThat(GradePolicy.grade(2, new BigDecimal("99"))).isEqualTo("BEGINNER");
        assertThat(GradePolicy.grade(3, new BigDecimal("60"))).isEqualTo("EXPLORER");
        assertThat(GradePolicy.grade(3, new BigDecimal("59.99"))).isEqualTo("BEGINNER");
        assertThat(GradePolicy.grade(6, new BigDecimal("72.5"))).isEqualTo("PATHFINDER");
        assertThat(GradePolicy.grade(9, new BigDecimal("95"))).isEqualTo("PATHFINDER");
        assertThat(GradePolicy.grade(10, new BigDecimal("85"))).isEqualTo("NAVIGATOR");
        assertThat(GradePolicy.grade(10, new BigDecimal("65"))).isEqualTo("EXPLORER");
    }
}
