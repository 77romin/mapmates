package com.ssafy.mapmates.matching.strategy;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.StrategyScore;

/** E0: 점수 없이 필수 조건만 본다. 순위는 일정 시작 시각과 모집글 ID 로 정해진다. */
public final class FilterOnlyStrategy implements MatchingStrategy {

    @Override
    public AlgorithmType type() {
        return AlgorithmType.E0_FILTER_ONLY;
    }

    @Override
    public StrategyScore evaluate(MatchingContext context, PreparedCandidate candidate) {
        return new StrategyScore(type(), null, null, null, 0.0, ScoreStatus.NOT_APPLICABLE);
    }
}
