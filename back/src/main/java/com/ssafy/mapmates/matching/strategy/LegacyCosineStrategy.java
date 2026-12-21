package com.ssafy.mapmates.matching.strategy;

import java.util.Set;

import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.StrategyScore;

/**
 * E1: 이전 서비스의 취향 일치도 방식(코사인 유사도)을 비교 기준선으로 남긴다.
 * 이전에는 자유 태그를 썼지만 지금은 두 사람의 관심사 코드 집합으로 계산한다.
 * 방향이 없고(A,B 와 B,A 가 같다), 정보가 없으면 0 으로 본다. 표시 값에 맞춰 소수 둘째 자리로 반올림한다.
 */
public final class LegacyCosineStrategy implements MatchingStrategy {

    @Override
    public AlgorithmType type() {
        return AlgorithmType.E1_LEGACY_COSINE;
    }

    @Override
    public StrategyScore evaluate(MatchingContext context, PreparedCandidate candidate) {
        double raw = cosine(context.requesterProfile().actualInterests(), candidate.candidate().hostProfile().actualInterests());
        return new StrategyScore(type(), Math.round(raw * 100) / 100.0, null, null, 0.0, ScoreStatus.SCORED);
    }

    /** 있고 없음만 나타내는 벡터의 코사인 유사도: |A ∩ B| / sqrt(|A| × |B|) */
    static double cosine(Set<Interest> a, Set<Interest> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0.0;
        long common = a.stream().filter(b::contains).count();
        return common / Math.sqrt((double) a.size() * b.size());
    }
}
