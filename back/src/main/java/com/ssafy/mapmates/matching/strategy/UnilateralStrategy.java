package com.ssafy.mapmates.matching.strategy;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.DirectionalScore;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.StrategyScore;
import com.ssafy.mapmates.matching.policy.PreferenceDefaults;
import com.ssafy.mapmates.matching.scoring.ScoringInput;
import com.ssafy.mapmates.matching.scoring.WeightedScorer;

/** E2: 찾는 사람의 선호만 본다 (A→B). */
public final class UnilateralStrategy implements MatchingStrategy {
    private final WeightedScorer weightedScorer;

    public UnilateralStrategy(WeightedScorer weightedScorer) {
        this.weightedScorer = weightedScorer;
    }

    @Override
    public AlgorithmType type() {
        return AlgorithmType.E2_UNILATERAL;
    }

    @Override
    public StrategyScore evaluate(MatchingContext context, PreparedCandidate candidate) {
        DirectionalScore scoreAB = weightedScorer.score(requesterView(context, candidate));
        return new StrategyScore(type(), scoreAB.score(), scoreAB, null, scoreAB.coverage(), scoreAB.status());
    }

    /** 찾는 사람의 선호로 모집자를 보는 입력. 비워 둔 선호는 기본값(D41)으로 채운다. */
    static ScoringInput requesterView(MatchingContext context, PreparedCandidate candidate) {
        MatchingCriteria criteria = context.effectiveCriteria();
        return new ScoringInput(
                PreferenceDefaults.apply(criteria.softPreferences(), criteria.hardConstraints(), context.requesterProfile()),
                candidate.candidate().hostProfile(), candidate, Direction.A_TO_B, context.policy(),
                criteria.ignoredSoftFactors());
    }
}
