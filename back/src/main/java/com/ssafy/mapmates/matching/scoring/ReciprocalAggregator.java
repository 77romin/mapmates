package com.ssafy.mapmates.matching.scoring;

import com.ssafy.mapmates.matching.model.DirectionalScore;

public interface ReciprocalAggregator {
    /** 두 방향 점수를 하나로 합친다. 한쪽이라도 점수가 없으면 null. */
    Double aggregate(DirectionalScore scoreAB, DirectionalScore scoreBA);
}
