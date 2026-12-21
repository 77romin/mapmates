package com.ssafy.mapmates.matching.strategy;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.scoring.HarmonicMeanAggregator;
import com.ssafy.mapmates.matching.scoring.WeightedScorer;

public final class StrategyRegistry {
    private final Map<AlgorithmType, MatchingStrategy> strategies = new EnumMap<>(AlgorithmType.class);

    public StrategyRegistry(List<MatchingStrategy> list) {
        for (MatchingStrategy strategy : list) {
            if (strategies.put(strategy.type(), strategy) != null) {
                throw new IllegalArgumentException("Duplicate strategy for " + strategy.type());
            }
        }
    }

    public static StrategyRegistry defaults() {
        WeightedScorer scorer = WeightedScorer.defaults();
        return new StrategyRegistry(List.of(new FilterOnlyStrategy(), new LegacyCosineStrategy(),
                new UnilateralStrategy(scorer), new ReciprocalStrategy(scorer, new HarmonicMeanAggregator())));
    }

    public MatchingStrategy get(AlgorithmType type) {
        MatchingStrategy strategy = strategies.get(type);
        if (strategy == null) throw new IllegalArgumentException("No strategy for " + type);
        return strategy;
    }
}
