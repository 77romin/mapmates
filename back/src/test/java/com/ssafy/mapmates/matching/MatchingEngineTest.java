package com.ssafy.mapmates.matching;

import static com.ssafy.mapmates.matching.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.AlgorithmType;
import com.ssafy.mapmates.matching.model.CandidateSnapshot;
import com.ssafy.mapmates.matching.model.Direction;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingEvidence;
import com.ssafy.mapmates.matching.model.MatchingResponse;
import com.ssafy.mapmates.matching.model.MatchingResult;
import com.ssafy.mapmates.matching.model.PreparedBatch;
import com.ssafy.mapmates.matching.model.PublicFactorEvidence;
import com.ssafy.mapmates.matching.model.RejectionReason;
import com.ssafy.mapmates.matching.model.ScoreStatus;
import com.ssafy.mapmates.matching.model.ScoredCandidate;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TravelProfile;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;
import com.ssafy.mapmates.matching.strategy.StrategyRegistry;

/** 필터부터 순위, 근거까지 이어서 본다. 점수 기대값은 설계 문서의 교토 검증 예시다. */
class MatchingEngineTest {
    private static final double EPS = 1e-9;
    private final MatchingEngine engine = MatchingEngine.defaults();

    private static CandidateSnapshot kyotoSnapshot(MatchingCandidate... candidates) {
        return new CandidateSnapshot(context(kyotoA(), kyotoCriteria()), List.of(candidates));
    }

    private static Double factor(List<FactorScore> factors, Factor factor) {
        return factors.stream().filter(f -> f.factor() == factor).findFirst().orElseThrow().score();
    }

    @Test
    void 교토_예시의_양방향_점수는_77_95점이다() {
        MatchingResponse response = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E3_RECIPROCAL, 10);

        MatchingResult result = response.results().get(0);
        assertThat(result.scoreAB()).isCloseTo(0.9000, within(EPS));
        assertThat(result.scoreBA()).isCloseTo(0.6875, within(EPS));
        assertThat(result.reciprocalScore()).isCloseTo(0.779527559, within(EPS));
        assertThat(result.rankingScore()).isEqualTo(result.reciprocalScore());
        assertThat(result.displayScore()).isEqualTo(77.95);
        assertThat(result.scoreStatus()).isEqualTo(ScoreStatus.SCORED);
        assertThat(result.rank()).isEqualTo(1);
        assertThat(result.matchedPlanItemIds()).containsExactly(1001, 1002);
        assertThat(result.matchedMinutes()).isEqualTo(210);
        assertThat(result.estimatedCostKrw()).isEqualTo(80_000L);
    }

    @Test
    void 교토_예시의_항목별_점수가_설계_문서와_같다() {
        MatchingContext context = context(kyotoA(), kyotoCriteria());
        PreparedBatch batch = engine.prepare(new CandidateSnapshot(context, List.of(kyotoPost(10))));

        ScoredCandidate scored = engine.execute(context, batch.prepared(),
                StrategyRegistry.defaults().get(AlgorithmType.E3_RECIPROCAL), 10).get(0);

        List<FactorScore> ab = scored.score().scoreAB().factors();
        assertThat(factor(ab, Factor.PACE)).isCloseTo(0.75, within(EPS));
        assertThat(factor(ab, Factor.BUDGET)).isCloseTo(1.00, within(EPS));
        assertThat(factor(ab, Factor.INTERESTS)).isCloseTo(1.00, within(EPS));
        assertThat(factor(ab, Factor.START_TIME)).isCloseTo(0.8333, within(5e-5));
        List<FactorScore> ba = scored.score().scoreBA().factors();
        assertThat(factor(ba, Factor.PACE)).isCloseTo(0.50, within(EPS));
        assertThat(factor(ba, Factor.BUDGET)).isCloseTo(0.9167, within(5e-5));
        assertThat(factor(ba, Factor.INTERESTS)).isCloseTo(0.50, within(EPS));
        assertThat(factor(ba, Factor.START_TIME)).isCloseTo(0.9167, within(5e-5));
        assertThat(scored.score().rankingCoverage()).isCloseTo(1.0, within(EPS));
    }

    @Test
    void 단방향은_찾는_사람의_만족만_본다() {
        MatchingResult result = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E2_UNILATERAL, 10).results().get(0);

        assertThat(result.rankingScore()).isCloseTo(0.9000, within(EPS));
        assertThat(result.displayScore()).isEqualTo(90.0);
        assertThat(result.scoreBA()).isNull();
        assertThat(result.reciprocalScore()).isNull();
    }

    @Test
    void 필터만_쓰는_방식은_점수_없이_일정이_이른_순으로_나열한다() {
        MatchingCandidate later = candidate(10, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE,
                List.of(item(10, 1, KYOTO, "2027-03-11T10:00", "2027-03-11T13:00", 10_000)));
        MatchingCandidate earlier = candidate(20, 3, profile(3, 3, Set.of()), HardConstraints.NONE, SoftPreferences.NONE,
                List.of(item(20, 2, KYOTO, "2027-03-10T10:00", "2027-03-10T13:00", 10_000)));

        MatchingResponse response = engine.run(kyotoSnapshot(later, earlier), AlgorithmType.E0_FILTER_ONLY, 10);

        assertThat(response.results()).extracting(MatchingResult::postId).containsExactly(20, 10);
        assertThat(response.results()).allSatisfy(r -> {
            assertThat(r.rankingScore()).isNull();
            assertThat(r.displayScore()).isNull();
            assertThat(r.scoreStatus()).isEqualTo(ScoreStatus.NOT_APPLICABLE);
        });
    }

    @Test
    void 기존_방식은_두_사람의_관심사_코사인_유사도를_쓴다() {
        MatchingResult result = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E1_LEGACY_COSINE, 10).results().get(0);

        // A {사진, 맛집}, B {사진, 맛집, 문화} → 2 / sqrt(2 × 3) = 0.8165 → 0.82
        assertThat(result.rankingScore()).isEqualTo(0.82);
        assertThat(result.displayScore()).isEqualTo(82.0);
    }

    @Test
    void 네_가지_방식은_같은_후보_집합을_받는다() {
        MatchingCandidate overBudget = candidate(30, 4, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE,
                List.of(item(30, 3, KYOTO, "2027-03-12T10:00", "2027-03-12T13:00", 500_000)));
        CandidateSnapshot snapshot = kyotoSnapshot(kyotoPost(10), overBudget);

        for (AlgorithmType algorithm : AlgorithmType.values()) {
            MatchingResponse response = engine.run(snapshot, algorithm, 10);
            assertThat(response.results()).extracting(MatchingResult::postId).containsExactly(10);
            assertThat(response.retrievedCandidateCount()).isEqualTo(2);
            assertThat(response.eligibleCandidateCount()).isEqualTo(1);
            assertThat(response.rejectionCounts()).containsEntry(RejectionReason.BUDGET_EXCEEDED, 1);
        }
    }

    @Test
    void 한쪽만_잘_맞는_후보보다_서로_고르게_맞는_후보가_앞에_온다() {
        // 20번 모집자는 A 의 선호에는 꼭 맞지만, 자신은 느린 속도와 다른 관심사를 원한다
        TravelProfile fastHost = profile(3, 3, Set.of(Interest.PHOTOGRAPHY, Interest.FOOD));
        SoftPreferences picky = new SoftPreferences(5, null, Set.of(Interest.NIGHTLIFE, Interest.SHOPPING), null);
        MatchingCandidate oneSided = candidate(20, 3, fastHost, HardConstraints.NONE, picky, kyotoItems(20));
        CandidateSnapshot snapshot = kyotoSnapshot(kyotoPost(10), oneSided);

        List<MatchingResult> unilateral = engine.run(snapshot, AlgorithmType.E2_UNILATERAL, 10).results();
        List<MatchingResult> reciprocal = engine.run(snapshot, AlgorithmType.E3_RECIPROCAL, 10).results();

        assertThat(unilateral).extracting(MatchingResult::postId).containsExactly(20, 10);
        assertThat(reciprocal).extracting(MatchingResult::postId).containsExactly(10, 20);
    }

    @Test
    void 비교할_정보가_모자란_후보는_지우지_않고_점수_없이_뒤에_둔다() {
        // 모집자가 속도와 관심사를 입력하지 않았고, A 는 예산과 시간 선호만 비교할 수 있다 → 0.45
        MatchingCandidate sparse = candidate(5, 3, profile(3, null, null), HardConstraints.NONE, SoftPreferences.NONE, kyotoItems(5));

        List<MatchingResult> results = engine.run(kyotoSnapshot(sparse, kyotoPost(10)), AlgorithmType.E2_UNILATERAL, 10).results();

        assertThat(results).extracting(MatchingResult::postId).containsExactly(10, 5);
        assertThat(results.get(1).rankingScore()).isNull();
        assertThat(results.get(1).displayScore()).isNull();
        assertThat(results.get(1).scoreStatus()).isEqualTo(ScoreStatus.INSUFFICIENT_DATA);
    }

    @Test
    void 상위_개수는_기본_10개_최대_50개다() {
        List<MatchingCandidate> many = new ArrayList<>();
        for (int i = 1; i <= 60; i++) many.add(candidate(i, 100 + i, kyotoB(), HardConstraints.NONE, kyotoSoftB(), kyotoItems(i)));
        CandidateSnapshot snapshot = new CandidateSnapshot(context(kyotoA(), kyotoCriteria()), many);

        assertThat(engine.run(snapshot, AlgorithmType.E3_RECIPROCAL, 0).results()).hasSize(10);
        assertThat(engine.run(snapshot, AlgorithmType.E3_RECIPROCAL, 3).results()).hasSize(3);
        assertThat(engine.run(snapshot, AlgorithmType.E3_RECIPROCAL, 999).results()).hasSize(50);
        // 점수가 모두 같으면 모집글 번호 순이고 순위는 1부터 이어진다
        List<MatchingResult> top3 = engine.run(snapshot, AlgorithmType.E3_RECIPROCAL, 3).results();
        assertThat(top3).extracting(MatchingResult::postId).containsExactly(1, 2, 3);
        assertThat(top3).extracting(MatchingResult::rank).containsExactly(1, 2, 3);
    }

    @Test
    void 같은_입력이면_후보_순서가_달라도_결과가_같다() {
        MatchingCandidate other = candidate(20, 3, profile(3, 3, Set.of(Interest.FOOD)), HardConstraints.NONE, kyotoSoftB(),
                kyotoItems(20));

        List<MatchingResult> first = engine.run(kyotoSnapshot(kyotoPost(10), other), AlgorithmType.E3_RECIPROCAL, 10).results();
        List<MatchingResult> second = engine.run(kyotoSnapshot(other, kyotoPost(10)), AlgorithmType.E3_RECIPROCAL, 10).results();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void 표시_점수는_둘째_자리로_반올림하고_점수가_없으면_0이_아니라_null이다() {
        assertThat(MatchingEngine.displayScore(0.779527559)).isEqualTo(77.95);
        assertThat(MatchingEngine.displayScore(0.86)).isEqualTo(86.0);
        assertThat(MatchingEngine.displayScore(0.99995)).isEqualTo(100.0);
        assertThat(MatchingEngine.displayScore(0.0)).isEqualTo(0.0);
        assertThat(MatchingEngine.displayScore(null)).isNull();
    }

    // ---- 근거 ----

    @Test
    void 근거에는_이유_코드와_공개해도_되는_값만_담는다() {
        MatchingEvidence evidence = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E3_RECIPROCAL, 10)
                .results().get(0).evidence();

        assertThat(evidence.hardConstraintsPassed()).isTrue();
        assertThat(evidence.policyVersion()).isEqualTo(MatchingPolicy.defaults().version());
        assertThat(evidence.algorithmVersion()).isEqualTo("E3_RECIPROCAL");
        assertThat(evidence.evaluatedAt()).isEqualTo(NOW);
        assertThat(evidence.factorEvidence()).hasSize(8);

        PublicFactorEvidence interests = find(evidence, Factor.INTERESTS, Direction.A_TO_B);
        assertThat(interests.reasonCode()).isEqualTo("INTEREST_ALL");
        assertThat(interests.safeFacts()).containsEntry("commonInterests", List.of("FOOD", "PHOTOGRAPHY"));
        PublicFactorEvidence pace = find(evidence, Factor.PACE, Direction.A_TO_B);
        assertThat(pace.reasonCode()).isEqualTo("PACE_MATCH");
        // 차이만 알려 주고 두 사람의 속도 값 자체는 싣지 않는다
        assertThat(pace.safeFacts()).containsOnlyKeys("paceDifference");
    }

    @Test
    void 모집자_쪽_근거는_비공개_선호를_지키기_위해_값을_비운다() {
        MatchingEvidence evidence = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E3_RECIPROCAL, 10)
                .results().get(0).evidence();

        assertThat(evidence.factorEvidence()).filteredOn(e -> e.direction() == Direction.B_TO_A).hasSize(4)
                .allSatisfy(e -> assertThat(e.safeFacts()).isEmpty());
        assertThat(find(evidence, Factor.BUDGET, Direction.B_TO_A).reasonCode()).isEqualTo("BUDGET_UNDER");
    }

    @Test
    void 잘_맞는_점과_맞춰볼_점을_나눠_준다() {
        MatchingEvidence evidence = engine.run(kyotoSnapshot(kyotoPost(10)), AlgorithmType.E3_RECIPROCAL, 10)
                .results().get(0).evidence();

        // 관심사는 양쪽 모두 겹친다. 속도(B 기준 2단계 차이), 예산(B 기준 미달), 시작 시간(A 기준 2시간 차이)은 맞춰볼 점이다.
        assertThat(evidence.matchedFactors()).containsExactly(Factor.INTERESTS);
        assertThat(evidence.differences()).containsExactlyInAnyOrder(Factor.PACE, Factor.BUDGET, Factor.START_TIME);
        assertThat(evidence.unknownFactors()).isEmpty();
    }

    private static PublicFactorEvidence find(MatchingEvidence evidence, Factor factor, Direction direction) {
        return evidence.factorEvidence().stream().filter(e -> e.factor() == factor && e.direction() == direction)
                .findFirst().orElseThrow();
    }
}
