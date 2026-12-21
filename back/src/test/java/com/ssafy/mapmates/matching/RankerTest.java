package com.ssafy.mapmates.matching;

import static com.ssafy.mapmates.matching.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.ScoredCandidate;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.StrategyScore;
import com.ssafy.mapmates.matching.ranking.DefaultRanker;

/** 동점 처리 순서: 점수 있음 → 점수 → coverage → 첫 일정 시작 → 모집글 번호. */
class RankerTest {
    private final DefaultRanker ranker = new DefaultRanker();

    private static ScoredCandidate scored(int postId, Double score, double coverage, String firstStart) {
        List<RecruitableItem> items = List.of(item(postId, postId, KYOTO, firstStart, "2027-03-20T23:00", 0));
        MatchingCandidate candidate = candidate(postId, 100 + postId, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items);
        return new ScoredCandidate(new PreparedCandidate(candidate, items, 60, 0L, SoftPreferences.NONE),
                new StrategyScore(AlgorithmType.E3_RECIPROCAL, score, null, null, coverage,
                        score == null ? ScoreStatus.INSUFFICIENT_DATA : ScoreStatus.SCORED));
    }

    private List<Integer> order(ScoredCandidate... candidates) {
        return ranker.rank(List.of(candidates), 50).stream().map(c -> c.candidate().candidate().postId()).toList();
    }

    @Test
    void 점수가_있는_후보가_먼저_오고_점수가_높은_순이다() {
        assertThat(order(
                scored(1, null, 1.0, "2027-03-10T09:00"),
                scored(2, 0.50, 1.0, "2027-03-10T09:00"),
                scored(3, 0.90, 1.0, "2027-03-10T09:00"),
                scored(4, 0.0, 1.0, "2027-03-10T09:00"))).containsExactly(3, 2, 4, 1);
    }

    @Test
    void 점수가_같으면_비교한_항목이_많은_후보가_앞이다() {
        assertThat(order(
                scored(1, 0.80, 0.55, "2027-03-10T09:00"),
                scored(2, 0.80, 1.00, "2027-03-10T09:00"))).containsExactly(2, 1);
    }

    @Test
    void 그래도_같으면_일정이_이른_순_다음은_모집글_번호_순이다() {
        assertThat(order(
                scored(3, 0.80, 1.0, "2027-03-12T09:00"),
                scored(2, 0.80, 1.0, "2027-03-10T09:00"),
                scored(1, 0.80, 1.0, "2027-03-12T09:00"))).containsExactly(2, 1, 3);
    }

    @Test
    void 소수_9자리_아래의_계산_오차는_동점으로_본다() {
        // 0.1 + 0.2 는 0.30000000000000004 다. 번호가 큰 쪽이 오차만큼 높아도 번호 순을 따른다.
        assertThat(order(
                scored(2, 0.1 + 0.2, 1.0, "2027-03-10T09:00"),
                scored(1, 0.3, 1.0, "2027-03-10T09:00"))).containsExactly(1, 2);
    }

    @Test
    void 화면에_같은_점수로_보여도_실제_점수로_순위를_정한다() {
        // 둘 다 77.95 로 보이지만 실제 점수는 다르다
        assertThat(order(
                scored(1, 0.77946, 1.0, "2027-03-10T09:00"),
                scored(2, 0.77954, 1.0, "2027-03-10T09:00"))).containsExactly(2, 1);
    }

    @Test
    void 요청한_개수까지만_주고_모자라면_있는_만큼만_준다() {
        List<ScoredCandidate> three = List.of(
                scored(1, 0.3, 1.0, "2027-03-10T09:00"),
                scored(2, 0.9, 1.0, "2027-03-10T09:00"),
                scored(3, 0.6, 1.0, "2027-03-10T09:00"));

        assertThat(ranker.rank(three, 2)).extracting(c -> c.candidate().candidate().postId()).containsExactly(2, 3);
        assertThat(ranker.rank(three, 10)).hasSize(3);
    }
}
