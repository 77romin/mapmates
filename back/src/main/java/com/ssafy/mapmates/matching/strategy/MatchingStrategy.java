package com.ssafy.mapmates.matching.strategy;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.StrategyScore;

/** E0~E3 를 같은 모양으로 부른다. 모두 필수 조건을 통과한 같은 후보 목록을 받는다. */
public interface MatchingStrategy {
    AlgorithmType type();

    StrategyScore evaluate(MatchingContext context, PreparedCandidate candidate);
}
