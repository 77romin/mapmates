package com.ssafy.mapmates.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 평가 점수와 등급 계산. 순수 계산이라 DB 를 모른다.
 * 평가 한 건의 점수는 다섯 항목(1~5)에 가중치 30·30·20·10·10 을 곱해 20~100 으로 만든다.
 * 보정 점수는 평가가 적을 때 한두 건에 휘둘리지 않게, 70점짜리 평가 5건을 미리 받은 것으로 치고 평균을 낸다.
 */
public final class GradePolicy {
    public static final String BEGINNER = "BEGINNER";
    public static final String EXPLORER = "EXPLORER";
    public static final String PATHFINDER = "PATHFINDER";
    public static final String NAVIGATOR = "NAVIGATOR";

    static final int PRIOR_MEAN = 70;
    static final int PRIOR_WEIGHT = 5;

    private GradePolicy() {
    }

    public static int score(int promise, int manner, int communication, int participation, int rejoin) {
        return Math.round((promise * 30 + manner * 30 + communication * 20 + participation * 10 + rejoin * 10) / 5f);
    }

    public static BigDecimal average(int count, long sum) {
        return count == 0 ? null : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    /** 공개된 평가가 없으면 null. */
    public static BigDecimal adjusted(int count, long sum) {
        if (count == 0) return null;
        return BigDecimal.valueOf(PRIOR_MEAN * PRIOR_WEIGHT + sum).divide(BigDecimal.valueOf(PRIOR_WEIGHT + count), 2, RoundingMode.HALF_UP);
    }

    /** 등급은 평가 건수와 보정 점수를 함께 본다. 건수가 모자라면 점수가 높아도 올라가지 않는다. */
    public static String grade(int count, BigDecimal adjusted) {
        double score = adjusted == null ? 0 : adjusted.doubleValue();
        if (count >= 10 && score >= 85) return NAVIGATOR;
        if (count >= 5 && score >= 70) return PATHFINDER;
        if (count >= 3 && score >= 60) return EXPLORER;
        return BEGINNER;
    }
}
