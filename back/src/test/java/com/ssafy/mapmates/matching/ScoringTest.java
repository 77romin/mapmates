package com.ssafy.mapmates.matching;

import static com.ssafy.mapmates.matching.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.DirectionalScore;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.PreparedCandidate;
import com.ssafy.mapmates.matching.model.ReasonCode;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TravelProfile;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;
import com.ssafy.mapmates.matching.policy.PreferenceDefaults;
import com.ssafy.mapmates.matching.scoring.BudgetScorer;
import com.ssafy.mapmates.matching.scoring.CriterionScorer;
import com.ssafy.mapmates.matching.scoring.HarmonicMeanAggregator;
import com.ssafy.mapmates.matching.scoring.InterestScorer;
import com.ssafy.mapmates.matching.scoring.PaceScorer;
import com.ssafy.mapmates.matching.scoring.ScoringInput;
import com.ssafy.mapmates.matching.scoring.TimeScorer;
import com.ssafy.mapmates.matching.scoring.WeightedScorer;

/** 항목별 점수와 종합 점수. 기대값은 설계 문서(③ 점수 계산 정책)의 수식과 예시에서 가져왔다. */
class ScoringTest {
    private static final MatchingPolicy POLICY = MatchingPolicy.defaults();
    private static final double EPS = 1e-9;

    private static ScoringInput input(SoftPreferences preferences, TravelProfile partner, List<RecruitableItem> items, Long costKrw) {
        PreparedCandidate schedule = new PreparedCandidate(kyotoPost(10), items, 0, costKrw, SoftPreferences.NONE);
        return new ScoringInput(preferences, partner, schedule, Direction.A_TO_B, POLICY, Set.of());
    }

    private static SoftPreferences pace(Integer preferred) {
        return new SoftPreferences(preferred, null, null, null);
    }

    private static SoftPreferences budget(Long min, Long max) {
        return new SoftPreferences(null, new BudgetRange(min, max), null, null);
    }

    // ---- 속도 ----

    @Test
    void 속도_차이가_한_단계_벌어질_때마다_0_25씩_깎인다() {
        double[] expected = { 1.0, 0.75, 0.5, 0.25, 0.0 };
        for (int actual = 1; actual <= 5; actual++) {
            FactorScore score = new PaceScorer().score(input(pace(1), profile(B, actual, null), List.of(), null));
            assertThat(score.score()).isEqualTo(expected[actual - 1]);
        }
    }

    @Test
    void 속도를_한쪽이라도_모르면_0점이_아니라_비교하지_않는다() {
        FactorScore noPreference = new PaceScorer().score(input(pace(null), profile(B, 3, null), List.of(), null));
        FactorScore noActual = new PaceScorer().score(input(pace(3), profile(B, null, null), List.of(), null));

        assertThat(noPreference.score()).isNull();
        assertThat(noPreference.reasonCode()).isEqualTo(ReasonCode.PACE_UNKNOWN);
        assertThat(noActual.comparable()).isFalse();
    }

    // ---- 예산 ----

    @Test
    void 예산은_선호_범위_안이면_1이고_벗어난_만큼_깎인다() {
        SoftPreferences range = budget(50_000L, 100_000L);

        assertThat(budgetScore(range, 80_000L).score()).isEqualTo(1.0);
        assertThat(budgetScore(range, 50_000L).score()).isEqualTo(1.0);
        assertThat(budgetScore(range, 100_000L).score()).isEqualTo(1.0);
        assertThat(budgetScore(range, 110_000L).score()).isCloseTo(0.9, within(EPS));
        assertThat(budgetScore(range, 40_000L).score()).isCloseTo(0.9, within(EPS));
        assertThat(budgetScore(range, 250_000L).score()).isEqualTo(0.0);
    }

    @Test
    void 예산_이유_코드는_범위_안_초과_미달을_구분한다() {
        SoftPreferences range = budget(50_000L, 100_000L);

        assertThat(budgetScore(range, 80_000L).reasonCode()).isEqualTo(ReasonCode.BUDGET_IN_RANGE);
        FactorScore over = budgetScore(range, 110_000L);
        assertThat(over.reasonCode()).isEqualTo(ReasonCode.BUDGET_OVER);
        assertThat(over.internalFacts()).containsEntry("overKrw", 10_000L);
        FactorScore under = budgetScore(range, 40_000L);
        assertThat(under.reasonCode()).isEqualTo(ReasonCode.BUDGET_UNDER);
        assertThat(under.internalFacts()).containsEntry("underKrw", 10_000L);
    }

    @Test
    void 예산_범위는_한쪽만_정해도_된다() {
        // "10만 원 이내": 하한 없음
        assertThat(budgetScore(budget(null, 100_000L), 0L).score()).isEqualTo(1.0);
        assertThat(budgetScore(budget(null, 100_000L), 120_000L).score()).isCloseTo(0.8, within(EPS));
        // "5만 원 이상": 상한 없음. 하한을 기준으로 깎는다.
        assertThat(budgetScore(budget(50_000L, null), 1_000_000L).score()).isEqualTo(1.0);
        assertThat(budgetScore(budget(50_000L, null), 40_000L).score()).isCloseTo(0.8, within(EPS));
    }

    @Test
    void 선호_예산이나_일정_비용을_모르면_예산은_비교하지_않는다() {
        assertThat(budgetScore(SoftPreferences.NONE, 80_000L).score()).isNull();
        assertThat(budgetScore(budget(null, null), 80_000L).score()).isNull();
        FactorScore unknownCost = budgetScore(budget(50_000L, 100_000L), null);
        assertThat(unknownCost.score()).isNull();
        assertThat(unknownCost.reasonCode()).isEqualTo(ReasonCode.BUDGET_UNKNOWN);
    }

    private static FactorScore budgetScore(SoftPreferences preferences, Long costKrw) {
        return new BudgetScorer().score(input(preferences, kyotoB(), List.of(), costKrw));
    }

    // ---- 관심사 ----

    @Test
    void 관심사는_내가_바라는_것_가운데_상대가_가진_비율이라_방향에_따라_다르다() {
        Set<Interest> aActual = Set.of(Interest.PHOTOGRAPHY, Interest.FOOD);
        Set<Interest> bActual = Set.of(Interest.PHOTOGRAPHY, Interest.FOOD, Interest.CULTURE);
        SoftPreferences aWants = new SoftPreferences(null, null, Set.of(Interest.PHOTOGRAPHY, Interest.FOOD), null);
        SoftPreferences bWants = new SoftPreferences(null, null, Set.of(Interest.PHOTOGRAPHY, Interest.CULTURE), null);

        FactorScore aToB = new InterestScorer().score(input(aWants, profile(B, 4, bActual), List.of(), null));
        FactorScore bToA = new InterestScorer().score(input(bWants, profile(A, 2, aActual), List.of(), null));

        assertThat(aToB.score()).isEqualTo(1.0);
        assertThat(aToB.reasonCode()).isEqualTo(ReasonCode.INTEREST_ALL);
        assertThat(bToA.score()).isEqualTo(0.5);
        assertThat(bToA.reasonCode()).isEqualTo(ReasonCode.INTEREST_SOME);
        assertThat(bToA.internalFacts()).containsEntry("commonInterests", List.of("PHOTOGRAPHY"))
                .containsEntry("missingInterests", List.of("CULTURE"));
    }

    @Test
    void 바라는_관심사가_없거나_상대가_입력하지_않았으면_비교하지_않는다() {
        SoftPreferences wants = new SoftPreferences(null, null, Set.of(Interest.FOOD), null);

        assertThat(new InterestScorer().score(input(SoftPreferences.NONE, kyotoB(), List.of(), null)).score()).isNull();
        assertThat(new InterestScorer().score(input(wants, profile(B, 3, null), List.of(), null)).score()).isNull();
    }

    @Test
    void 상대가_관심사_없음으로_답했으면_모름이_아니라_0점이다() {
        SoftPreferences wants = new SoftPreferences(null, null, Set.of(Interest.FOOD), null);

        FactorScore score = new InterestScorer().score(input(wants, profile(B, 3, Set.of()), List.of(), null));

        assertThat(score.score()).isEqualTo(0.0);
        assertThat(score.reasonCode()).isEqualTo(ReasonCode.INTEREST_NONE);
    }

    // ---- 시작 시간 ----

    @Test
    void 시작_시간은_현지_시각으로_그날_첫_일정과_비교한다() {
        SoftPreferences nine = new SoftPreferences(null, null, null, LocalTime.of(9, 0));

        FactorScore score = new TimeScorer().score(input(nine, kyotoB(), kyotoItems(10), null));

        // 첫 일정 11:00, 선호 09:00 → 120분 차이 → 1 - 120/720
        assertThat(score.score()).isCloseTo(1 - 120.0 / 720, within(EPS));
        assertThat(score.internalFacts()).containsEntry("actualStartTime", "11:00").containsEntry("differenceMinutes", 120L);
        assertThat(score.reasonCode()).isEqualTo(ReasonCode.START_TIME_DIFF);
    }

    @Test
    void 여러_날이면_날마다_계산해_평균한다() {
        SoftPreferences nine = new SoftPreferences(null, null, null, LocalTime.of(9, 0));
        List<RecruitableItem> items = List.of(
                item(10, 1, KYOTO, "2027-03-10T11:00", "2027-03-10T12:00", 0),
                item(10, 2, KYOTO, "2027-03-10T15:00", "2027-03-10T16:00", 0),
                item(10, 3, KYOTO, "2027-03-11T09:00", "2027-03-11T10:00", 0));

        FactorScore score = new TimeScorer().score(input(nine, kyotoB(), items, null));

        assertThat(score.score()).isCloseTo(((1 - 120.0 / 720) + 1.0) / 2, within(EPS));
    }

    @Test
    void 시작_시간_차이가_12시간을_넘어도_점수는_0_아래로_내려가지_않는다() {
        SoftPreferences midnight = new SoftPreferences(null, null, null, LocalTime.of(0, 0));
        List<RecruitableItem> items = List.of(item(10, 1, KYOTO, "2027-03-10T23:00", "2027-03-10T23:30", 0));

        assertThat(new TimeScorer().score(input(midnight, kyotoB(), items, null)).score()).isEqualTo(0.0);
    }

    @Test
    void 선호_시작_시간이_없으면_비교하지_않는다() {
        assertThat(new TimeScorer().score(input(SoftPreferences.NONE, kyotoB(), kyotoItems(10), null)).score()).isNull();
    }

    // ---- 종합 점수 ----

    private static CriterionScorer fixed(Factor factor, Double value) {
        return new CriterionScorer() {
            @Override
            public Factor factor() {
                return factor;
            }

            @Override
            public FactorScore score(ScoringInput input) {
                return new FactorScore(factor, input.direction(), value, POLICY.weight(factor), ReasonCode.PACE_MATCH, Map.of());
            }
        };
    }

    private static DirectionalScore weighted(Double pace, Double budget, Double interests, Double time) {
        WeightedScorer scorer = new WeightedScorer(List.of(fixed(Factor.PACE, pace), fixed(Factor.BUDGET, budget),
                fixed(Factor.INTERESTS, interests), fixed(Factor.START_TIME, time)));
        return scorer.score(new ScoringInput(SoftPreferences.NONE, kyotoB(), null, Direction.A_TO_B, POLICY, Set.of()));
    }

    @Test
    void 모르는_항목은_빼고_남은_가중치로_다시_나눈다() {
        // 설계 문서 예시: 0.75 / 1.00 / 모름 / 0.80 → coverage 0.75, 점수 0.86
        DirectionalScore score = weighted(0.75, 1.00, null, 0.80);

        assertThat(score.coverage()).isCloseTo(0.75, within(EPS));
        assertThat(score.score()).isCloseTo(0.86, within(EPS));
        assertThat(score.comparableFactorCount()).isEqualTo(3);
        assertThat(score.status()).isEqualTo(ScoreStatus.SCORED);
    }

    @Test
    void 비교할_항목이_하나뿐이면_점수를_내지_않는다() {
        DirectionalScore score = weighted(1.0, null, null, null);

        assertThat(score.score()).isNull();
        assertThat(score.status()).isEqualTo(ScoreStatus.INSUFFICIENT_DATA);
    }

    @Test
    void 비교한_가중치_합이_절반에_못_미치면_점수를_내지_않는다() {
        // 관심사 0.25 + 시작 시간 0.15 = 0.40
        assertThat(weighted(null, null, 1.0, 1.0).score()).isNull();
        // 속도 0.30 + 시작 시간 0.15 = 0.45
        assertThat(weighted(1.0, null, null, 1.0).score()).isNull();
        // 예산 0.30 + 관심사 0.25 = 0.55
        assertThat(weighted(null, 1.0, 0.0, null).score()).isCloseTo(0.30 / 0.55, within(EPS));
    }

    @Test
    void 사용자가_뺀_항목은_계산에서_빠진다() {
        PreparedCandidate schedule = new PreparedCandidate(kyotoPost(10), kyotoItems(10), 210, 80_000L, SoftPreferences.NONE);
        ScoringInput input = new ScoringInput(kyotoSoftA(), kyotoB(), schedule, Direction.A_TO_B, POLICY, Set.of(Factor.BUDGET));

        DirectionalScore score = WeightedScorer.defaults().score(input);

        assertThat(score.coverage()).isCloseTo(0.70, within(EPS));
        assertThat(score.comparableFactorCount()).isEqualTo(3);
    }

    // ---- 양방향 ----

    private static DirectionalScore directional(Double score) {
        return new DirectionalScore(score, 1.0, 4, score == null ? ScoreStatus.INSUFFICIENT_DATA : ScoreStatus.SCORED, List.of());
    }

    private static Double harmonic(Double a, Double b) {
        return new HarmonicMeanAggregator().aggregate(directional(a), directional(b));
    }

    @Test
    void 조화평균은_한쪽만_높은_조합을_낮게_본다() {
        assertThat(harmonic(0.9, 0.9)).isCloseTo(0.9, within(EPS));
        assertThat(harmonic(1.0, 0.8)).isCloseTo(0.8889, within(5e-5));
        assertThat(harmonic(0.9, 0.5)).isCloseTo(0.6429, within(5e-5));
        assertThat(harmonic(1.0, 0.2)).isCloseTo(0.3333, within(5e-5));
        assertThat(harmonic(1.0, 0.0)).isEqualTo(0.0);
        assertThat(harmonic(0.0, 0.0)).isEqualTo(0.0);
    }

    @Test
    void 한쪽_점수가_없으면_다른_쪽_점수로_대신하지_않는다() {
        assertThat(harmonic(0.9, null)).isNull();
        assertThat(harmonic(null, 0.9)).isNull();
    }

    // ---- 기본값 ----

    @Test
    void 비워_둔_선호_속도는_내_속도로_선호_예산은_0원부터_최대_예산으로_채운다() {
        SoftPreferences filled = PreferenceDefaults.apply(SoftPreferences.NONE, hard(100_000L, null), profile(A, 2, null));

        assertThat(filled.preferredPace()).isEqualTo(2);
        assertThat(filled.preferredBudget()).isEqualTo(new BudgetRange(0L, 100_000L));
        assertThat(filled.preferredInterests()).isEmpty();
        assertThat(filled.preferredStartTime()).isNull();
    }

    @Test
    void 직접_정한_선호는_기본값으로_덮어쓰지_않는다() {
        SoftPreferences filled = PreferenceDefaults.apply(kyotoSoftA(), hard(100_000L, null), kyotoA());

        assertThat(filled).isEqualTo(kyotoSoftA());
        assertThat(PreferenceDefaults.apply(SoftPreferences.NONE, HardConstraints.NONE, profile(A, null, null)))
                .isEqualTo(SoftPreferences.NONE);
    }
}
