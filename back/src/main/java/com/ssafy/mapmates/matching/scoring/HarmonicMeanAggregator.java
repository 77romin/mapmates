package com.ssafy.mapmates.matching.scoring;

import com.ssafy.mapmates.matching.model.DirectionalScore;

/**
 * 조화평균 2ab / (a + b). 한쪽만 높은 후보보다 서로 고르게 맞는 후보가 앞에 온다.
 * 한쪽 점수가 없다고 다른 쪽 점수를 대신 쓰지 않는다.
 */
public final class HarmonicMeanAggregator implements ReciprocalAggregator {

    @Override
    public Double aggregate(DirectionalScore scoreAB, DirectionalScore scoreBA) {
        if (scoreAB.score() == null || scoreBA.score() == null) return null;
        double a = scoreAB.score();
        double b = scoreBA.score();
        if (!Double.isFinite(a) || !Double.isFinite(b) || a < 0 || a > 1 || b < 0 || b > 1) {
            throw new IllegalArgumentException("Invalid directional score");
        }
        if (a + b == 0.0) return 0.0;
        return (2.0 * a * b) / (a + b);
    }
}
