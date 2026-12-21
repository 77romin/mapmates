package com.ssafy.mapmates.matching.strategy;

import java.util.Set;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.DirectionalScore;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.StrategyScore;
import com.ssafy.mapmates.matching.scoring.ReciprocalAggregator;
import com.ssafy.mapmates.matching.scoring.ScoringInput;
import com.ssafy.mapmates.matching.scoring.WeightedScorer;

/**
 * E3: 양방향. 동행은 상대가 수락해야 이루어지므로 찾는 사람의 만족(A→B)과 모집자의 만족(B→A)을 함께 본다.
 * 동점 처리에 쓰는 coverage 는 두 방향 가운데 낮은 값이다.
 */
public final class ReciprocalStrategy implements MatchingStrategy {
    private final WeightedScorer weightedScorer;
    private final ReciprocalAggregator aggregator;

    public ReciprocalStrategy(WeightedScorer weightedScorer, ReciprocalAggregator aggregator) {
        this.weightedScorer = weightedScorer;
        this.aggregator = aggregator;
    }

    @Override
    public AlgorithmType type() {
        return AlgorithmType.E3_RECIPROCAL;
    }

    @Override
    public StrategyScore evaluate(MatchingContext context, PreparedCandidate candidate) {
        DirectionalScore scoreAB = weightedScorer.score(UnilateralStrategy.requesterView(context, candidate));
        DirectionalScore scoreBA = weightedScorer.score(new ScoringInput(candidate.hostEffectivePreferences(),
                context.requesterProfile(), candidate, Direction.B_TO_A, context.policy(), Set.of()));
        Double reciprocal = aggregator.aggregate(scoreAB, scoreBA);
        return new StrategyScore(type(), reciprocal, scoreAB, scoreBA, Math.min(scoreAB.coverage(), scoreBA.coverage()),
                reciprocal == null ? ScoreStatus.INSUFFICIENT_DATA : ScoreStatus.SCORED);
    }
}
