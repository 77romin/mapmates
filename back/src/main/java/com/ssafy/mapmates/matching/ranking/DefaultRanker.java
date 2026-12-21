package com.ssafy.mapmates.matching.ranking;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.ScoredCandidate;

/**
 * 정렬 기준 (앞의 것이 같을 때만 다음 것을 본다):
 * 1. 점수가 있는 후보 먼저  2. 점수 높은 순  3. coverage 높은 순  4. 함께할 첫 일정이 이른 순  5. 모집글 ID 작은 순
 * E0 는 점수가 없고 E1 은 coverage 가 0 이라 같은 비교식으로도 설계대로 정렬된다.
 */
public final class DefaultRanker implements Ranker {
    private static final Comparator<ScoredCandidate> ORDER = Comparator
            .comparing((ScoredCandidate c) -> c.score().rankingScore() != null, Comparator.reverseOrder())
            .thenComparing(c -> rankingKey(c.score().rankingScore()), Comparator.reverseOrder())
            .thenComparing(c -> rankingKey(c.score().rankingCoverage()), Comparator.reverseOrder())
            .thenComparing(DefaultRanker::earliestMatchedStart)
            .thenComparingInt(c -> c.candidate().candidate().postId());

    @Override
    public List<ScoredCandidate> rank(List<ScoredCandidate> candidates, int topK) {
        if (topK < 0) throw new IllegalArgumentException("topK must not be negative");
        return candidates.stream().sorted(ORDER).limit(topK).toList();
    }

    /** 부동소수점 오차로 순서가 흔들리지 않게 소수 9자리로 고정해 비교한다. 화면에 보이는 둘째 자리 값으로 순위를 정하지 않는다. */
    static long rankingKey(Double score) {
        return score == null ? -1L : Math.round(score * 1_000_000_000L);
    }

    private static Instant earliestMatchedStart(ScoredCandidate c) {
        return c.candidate().matchedItems().stream().map(RecruitableItem::start).min(Comparator.naturalOrder())
                .orElse(Instant.MAX);
    }
}
