package com.ssafy.mapmates.matching.scoring;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.ssafy.mapmates.matching.model.DirectionalScore;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.ReasonCode;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;

/**
 * 한 방향의 종합 점수. 비교할 수 없는 항목은 빼고 남은 가중치로 다시 나눈다.
 * 비교할 수 있는 항목이 너무 적으면(기본: 2개 미만 또는 가중치 합 0.5 미만) 점수를 내지 않는다.
 * 한 항목만 맞아서 100점이 되는 일을 막기 위해서다.
 */
public final class WeightedScorer {
    private final List<CriterionScorer> scorers;

    public WeightedScorer(List<CriterionScorer> scorers) {
        Set<Factor> seen = EnumSet.noneOf(Factor.class);
        for (CriterionScorer scorer : scorers) {
            if (!seen.add(scorer.factor())) throw new IllegalArgumentException("Duplicate scorer for " + scorer.factor());
        }
        this.scorers = List.copyOf(scorers);
    }

    public static WeightedScorer defaults() {
        return new WeightedScorer(List.of(new PaceScorer(), new BudgetScorer(), new InterestScorer(), new TimeScorer()));
    }

    public DirectionalScore score(ScoringInput input) {
        List<FactorScore> factors = scorers.stream().map(scorer -> scoreOne(scorer, input)).toList();

        int count = 0;
        double coverage = 0.0;
        double weightedSum = 0.0;
        for (FactorScore factor : factors) {
            if (!factor.comparable()) continue;
            double value = factor.score();
            if (!Double.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid factor score");
            count++;
            coverage += factor.weight();
            weightedSum += value * factor.weight();
        }

        MatchingPolicy policy = input.policy();
        if (count < policy.minComparableFactors() || coverage + 1e-12 < policy.minCoverage() || coverage <= 0) {
            return new DirectionalScore(null, coverage, count, ScoreStatus.INSUFFICIENT_DATA, factors);
        }
        return new DirectionalScore(Math.clamp(weightedSum / coverage, 0.0, 1.0), coverage, count, ScoreStatus.SCORED, factors);
    }

    /** 사용자가 빼 달라고 한 항목은 계산하지 않고 비교 불가로 둔다. */
    private FactorScore scoreOne(CriterionScorer scorer, ScoringInput input) {
        if (!input.ignoredFactors().contains(scorer.factor())) return scorer.score(input);
        ReasonCode code = switch (scorer.factor()) {
            case PACE -> ReasonCode.PACE_UNKNOWN;
            case BUDGET -> ReasonCode.BUDGET_UNKNOWN;
            case INTERESTS -> ReasonCode.INTEREST_UNKNOWN;
            case START_TIME -> ReasonCode.START_TIME_UNKNOWN;
        };
        return FactorScore.unknown(scorer.factor(), input.direction(), input.policy().weight(scorer.factor()), code, "IGNORED");
    }
}
