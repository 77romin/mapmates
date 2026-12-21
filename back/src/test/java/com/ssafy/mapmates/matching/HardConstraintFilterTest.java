package com.ssafy.mapmates.matching;

import static com.ssafy.mapmates.matching.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.filter.DefaultHardConstraintFilter;
import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.Destination;
import com.ssafy.mapmates.matching.model.FilterDecision;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.OccupiedSchedule;
import com.ssafy.mapmates.matching.model.Purpose;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.RejectionReason;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TravelProfile;

/** 필수 조건 필터. 하나라도 어기면 점수와 상관없이 후보에서 빠진다. */
class HardConstraintFilterTest {
    private static final int POST = 10;
    private final DefaultHardConstraintFilter filter = new DefaultHardConstraintFilter();

    private FilterDecision evaluate(MatchingContext context, MatchingCandidate candidate) {
        return filter.evaluate(context, candidate);
    }

    private FilterDecision evaluateKyoto(MatchingCriteria criteria) {
        return evaluate(context(kyotoA(), criteria), kyotoPost(POST));
    }

    private static List<Integer> ids(FilterDecision decision) {
        return decision.matchedItems().stream().map(RecruitableItem::planItemId).toList();
    }

    private static MatchingCandidate post(String status, boolean hostActive, java.time.Instant deadline) {
        return new MatchingCandidate(POST, POST * 10, B, "post", status, hostActive, deadline, Purpose.SIGHTSEEING, kyotoB(),
                hard(120_000L, 90), kyotoSoftB(), kyotoItems(POST));
    }

    @Test
    void 교토_예시는_두_일정_모두_통과하고_210분_8만원이다() {
        FilterDecision decision = evaluateKyoto(kyotoCriteria());

        assertThat(decision.passed()).isTrue();
        assertThat(ids(decision)).containsExactly(1001, 1002);
        assertThat(decision.matchedMinutes()).isEqualTo(210);
        assertThat(decision.estimatedCostKrw()).isEqualTo(80_000L);
        assertThat(decision.hostEffectivePreferences()).isEqualTo(kyotoSoftB());
    }

    // ---- 모집글과 관계 ----

    @Test
    void 내_모집글은_추천하지_않는다() {
        FilterDecision decision = evaluate(context(kyotoB(), kyotoCriteria()), kyotoPost(POST));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.reasons()).contains(RejectionReason.SELF_POST);
    }

    @Test
    void 모집이_끝났거나_마감이_지났거나_모집자가_활성이_아니면_뺀다() {
        MatchingContext context = context(kyotoA(), kyotoCriteria());

        assertThat(evaluate(context, post("CLOSED", true, null)).reasons()).containsExactly(RejectionReason.POST_CLOSED);
        assertThat(evaluate(context, post("OPEN", false, null)).reasons()).containsExactly(RejectionReason.MEMBER_INACTIVE);
        // 마감 시각 정각도 지난 것으로 본다
        assertThat(evaluate(context, post("OPEN", true, NOW)).reasons()).containsExactly(RejectionReason.POST_EXPIRED);
        assertThat(evaluate(context, post("OPEN", true, NOW.plusSeconds(1))).passed()).isTrue();
    }

    @Test
    void 차단_관계이거나_이미_신청한_모집글은_뺀다() {
        MatchingContext blocked = context(kyotoA(), kyotoCriteria(), Set.of(B), Set.of(), Map.of(), Set.of());
        MatchingContext applied = context(kyotoA(), kyotoCriteria(), Set.of(), Set.of(POST), Map.of(), Set.of());

        assertThat(evaluate(blocked, kyotoPost(POST)).reasons()).containsExactly(RejectionReason.BLOCKED_RELATION);
        assertThat(evaluate(applied, kyotoPost(POST)).reasons()).containsExactly(RejectionReason.DUPLICATE_APPLICATION);
    }

    // ---- 지역 ----

    @Test
    void 다른_도시의_일정은_함께할_일정에서_빠진다() {
        List<RecruitableItem> items = List.of(
                item(POST, 1, OSAKA, "2027-03-10T09:00", "2027-03-10T12:00", 10_000),
                item(POST, 2, KYOTO, "2027-03-10T13:00", "2027-03-10T15:00", 50_000));
        MatchingCandidate mixed = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items);
        MatchingCandidate osakaOnly = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items.subList(0, 1));
        MatchingContext context = context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE));

        assertThat(ids(evaluate(context, mixed))).containsExactly(2);
        assertThat(evaluate(context, osakaOnly).reasons())
                .containsExactlyInAnyOrder(RejectionReason.LOCATION_MISMATCH, RejectionReason.NO_ELIGIBLE_ITEMS);
    }

    @Test
    void 국내는_시도와_구군_코드로_비교하고_비워_둔_단계는_제한하지_않는다() {
        Destination seoulJongno = new Destination("KR", null, 1, 23);

        assertThat(new Destination("KR", null, 1, null).covers(seoulJongno)).isTrue();
        assertThat(new Destination("KR", null, 1, 23).covers(seoulJongno)).isTrue();
        assertThat(new Destination("KR", null, 1, 5).covers(seoulJongno)).isFalse();
        // 구군 번호가 같아도 시도가 다르면 다른 지역이다
        assertThat(new Destination("KR", null, 2, 23).covers(seoulJongno)).isFalse();
        assertThat(new Destination("JP", null, null, null).covers(seoulJongno)).isFalse();
    }

    // ---- 시간 ----

    @Test
    void 일정이_가능한_시간에_완전히_들어와야_한다() {
        // 경계가 정확히 같으면 포함한다
        assertThat(ids(evaluateKyoto(kyotoCriteria(window("2027-03-10T11:00", "2027-03-10T15:00"))))).containsExactly(1001, 1002);
        // 11:00~12:30 일정은 11:30 부터 가능한 사람과 일부만 겹치므로 고르지 않는다
        FilterDecision late = evaluateKyoto(kyotoCriteria(window("2027-03-10T11:30", "2027-03-10T15:00")));
        assertThat(ids(late)).containsExactly(1002);
        assertThat(late.matchedMinutes()).isEqualTo(120);
        assertThat(late.estimatedCostKrw()).isEqualTo(50_000L);
    }

    @Test
    void 가능한_시간이_여러_개면_어느_하나에만_들어와도_된다() {
        FilterDecision decision = evaluateKyoto(kyotoCriteria(
                window("2027-03-10T10:00", "2027-03-10T12:30"), window("2027-03-10T13:00", "2027-03-10T18:00")));

        assertThat(ids(decision)).containsExactly(1001, 1002);
    }

    @Test
    void 이미_시작한_일정은_고르지_않는다() {
        List<RecruitableItem> items = List.of(item(POST, 1, KYOTO, "2026-12-20T10:00", "2026-12-20T12:00", 0));
        MatchingCandidate past = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items);

        FilterDecision decision = evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), past);

        assertThat(decision.reasons()).contains(RejectionReason.TIME_MISMATCH, RejectionReason.NO_ELIGIBLE_ITEMS);
    }

    // ---- 정원과 일정 충돌 ----

    @Test
    void 이미_동행이_확정된_일정이나_모집을_닫은_일정은_고르지_않는다() {
        MatchingContext context = context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE), Set.of(), Set.of(),
                Map.of(), Set.of(1001));

        FilterDecision decision = evaluate(context, kyotoPost(POST));

        assertThat(ids(decision)).containsExactly(1002);
    }

    @Test
    void 비공개_일정은_후보가_되지_않는다() {
        RecruitableItem hidden = new RecruitableItem(POST, 1, 100, "hidden", KYOTO, at("2027-03-10T09:00"), at("2027-03-10T10:00"),
                TOKYO, 0, true, false, true);
        RecruitableItem closed = new RecruitableItem(POST, 2, 100, "closed", KYOTO, at("2027-03-10T10:00"), at("2027-03-10T11:00"),
                TOKYO, 0, true, true, false);
        MatchingCandidate candidate = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, List.of(hidden, closed));

        FilterDecision decision = evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), candidate);

        assertThat(decision.reasons()).containsExactlyInAnyOrder(RejectionReason.SLOT_FULL, RejectionReason.NO_ELIGIBLE_ITEMS);
    }

    @Test
    void 내_확정_일정과_겹치면_빼고_딱_붙어_있는_일정은_겹치지_않는다() {
        // 12:00~13:30 은 두 일정 모두와 겹친다
        OccupiedSchedule overlapping = new OccupiedSchedule(1, 99, A, 500, at("2027-03-10T12:00"), at("2027-03-10T13:30"));
        // 12:30~13:00 은 두 일정 사이에 딱 맞는다
        OccupiedSchedule adjacent = new OccupiedSchedule(2, 99, A, 501, at("2027-03-10T12:30"), at("2027-03-10T13:00"));

        FilterDecision conflict = evaluate(context(kyotoA(), kyotoCriteria(), Set.of(), Set.of(), Map.of(A, List.of(overlapping)),
                Set.of()), kyotoPost(POST));
        FilterDecision noConflict = evaluate(context(kyotoA(), kyotoCriteria(), Set.of(), Set.of(), Map.of(A, List.of(adjacent)),
                Set.of()), kyotoPost(POST));

        assertThat(conflict.reasons()).containsExactlyInAnyOrder(RejectionReason.SCHEDULE_CONFLICT, RejectionReason.NO_ELIGIBLE_ITEMS);
        assertThat(ids(noConflict)).containsExactly(1001, 1002);
    }

    @Test
    void 모집자의_다른_확정_일정과_겹쳐도_뺀다() {
        OccupiedSchedule hostBusy = new OccupiedSchedule(1, B, 77, 500, at("2027-03-10T11:30"), at("2027-03-10T12:00"));
        MatchingContext context = context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE), Set.of(), Set.of(),
                Map.of(B, List.of(hostBusy)), Set.of());

        assertThat(ids(evaluate(context, kyotoPost(POST)))).containsExactly(1002);
    }

    @Test
    void 같은_모집글의_일정끼리_시간이_겹치면_먼저_시작하는_것만_센다() {
        List<RecruitableItem> items = List.of(
                item(POST, 1, KYOTO, "2027-03-10T11:00", "2027-03-10T12:30", 10_000),
                item(POST, 2, KYOTO, "2027-03-10T12:00", "2027-03-10T13:00", 10_000));
        MatchingCandidate candidate = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items);

        FilterDecision decision = evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), candidate);

        assertThat(ids(decision)).containsExactly(1);
        assertThat(decision.matchedMinutes()).isEqualTo(90);
    }

    // ---- 최소 동행 시간 ----

    @Test
    void 최소_동행_시간은_두_사람의_요구_가운데_큰_값을_따른다() {
        // A 는 120분, B 는 240분을 요구한다. 함께할 시간은 210분이다.
        MatchingCandidate strictHost = candidate(POST, B, kyotoB(), hard(120_000L, 240), kyotoSoftB(), kyotoItems(POST));

        assertThat(evaluate(context(kyotoA(), kyotoCriteria()), strictHost).reasons())
                .containsExactly(RejectionReason.MIN_DURATION_NOT_MET);
        // A 가 가능한 시간이 줄어 90분만 남으면 A 의 요구(120분)를 못 채운다
        assertThat(evaluateKyoto(kyotoCriteria(window("2027-03-10T11:00", "2027-03-10T14:00"))).reasons())
                .containsExactly(RejectionReason.MIN_DURATION_NOT_MET);
    }

    // ---- 최대 예산 ----

    @Test
    void 예상_비용이_어느_한쪽의_최대_예산을_넘으면_일부_일정만_고르지_않고_후보를_뺀다() {
        MatchingCriteria tightRequester = criteria(hard(70_000L, null), SoftPreferences.NONE);
        MatchingCandidate tightHost = candidate(POST, B, kyotoB(), hard(70_000L, null), SoftPreferences.NONE, kyotoItems(POST));

        assertThat(evaluateKyoto(tightRequester).reasons()).containsExactly(RejectionReason.BUDGET_EXCEEDED);
        assertThat(evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), tightHost).reasons())
                .containsExactly(RejectionReason.BUDGET_EXCEEDED);
        // 정확히 최대 예산과 같으면 통과한다
        assertThat(evaluateKyoto(criteria(hard(80_000L, null), SoftPreferences.NONE)).passed()).isTrue();
    }

    @Test
    void 최대_예산이_있는데_비용을_모르는_일정이_있으면_뺀다() {
        List<RecruitableItem> items = List.of(
                item(POST, 1, KYOTO, "2027-03-10T11:00", "2027-03-10T12:30", 30_000),
                item(POST, 2, KYOTO, "2027-03-10T13:00", "2027-03-10T15:00", null));
        MatchingCandidate candidate = candidate(POST, B, kyotoB(), HardConstraints.NONE, SoftPreferences.NONE, items);

        FilterDecision capped = evaluate(context(kyotoA(), criteria(hard(100_000L, null), SoftPreferences.NONE)), candidate);
        FilterDecision uncapped = evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), candidate);

        assertThat(capped.reasons()).containsExactly(RejectionReason.BUDGET_UNKNOWN);
        // 최대 예산이 없으면 후보로 남고, 비용은 모름으로 둔다
        assertThat(uncapped.passed()).isTrue();
        assertThat(uncapped.estimatedCostKrw()).isNull();
    }

    // ---- 상대에게 바라는 필수 조건 ----

    private static HardConstraints wants(Set<Gender> genders, Integer minAge, Integer maxAge, Set<Boolean> smoking,
            Set<Interest> interests) {
        return new HardConstraints(null, null, genders, null, interests, minAge, maxAge, smoking);
    }

    private FilterDecision requesterWants(HardConstraints wants, TravelProfile host) {
        MatchingCandidate candidate = candidate(POST, B, host, HardConstraints.NONE, SoftPreferences.NONE, kyotoItems(POST));
        return evaluate(context(kyotoA(), criteria(wants, SoftPreferences.NONE)), candidate);
    }

    @Test
    void 성별_조건은_맞아야_하고_상대가_입력하지_않았으면_맞는_것으로_보지_않는다() {
        HardConstraints femaleOnly = wants(Set.of(Gender.FEMALE), null, null, null, null);

        assertThat(requesterWants(femaleOnly, profile(B, Gender.FEMALE, null, null)).passed()).isTrue();
        assertThat(requesterWants(femaleOnly, profile(B, Gender.MALE, null, null)).reasons())
                .containsExactly(RejectionReason.HARD_PREFERENCE_MISMATCH);
        assertThat(requesterWants(femaleOnly, profile(B, null, null, null)).reasons())
                .containsExactly(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
    }

    @Test
    void 나이_흡연_관심사_조건도_같은_방식으로_본다() {
        // 기준 시각이 2026년이므로 2000년생은 26세, 1990년생은 36세다
        HardConstraints twenties = wants(null, 20, 29, null, null);
        assertThat(requesterWants(twenties, profile(B, null, 2000, null)).passed()).isTrue();
        assertThat(requesterWants(twenties, profile(B, null, 1990, null)).reasons())
                .containsExactly(RejectionReason.HARD_PREFERENCE_MISMATCH);
        assertThat(requesterWants(twenties, profile(B, null, null, null)).reasons())
                .containsExactly(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);

        HardConstraints nonSmoker = wants(null, null, null, Set.of(false), null);
        assertThat(requesterWants(nonSmoker, profile(B, null, null, false)).passed()).isTrue();
        assertThat(requesterWants(nonSmoker, profile(B, null, null, true)).reasons())
                .containsExactly(RejectionReason.HARD_PREFERENCE_MISMATCH);

        HardConstraints mustLikeCulture = wants(null, null, null, null, Set.of(Interest.CULTURE));
        assertThat(requesterWants(mustLikeCulture, kyotoB()).passed()).isTrue();
        assertThat(requesterWants(mustLikeCulture, profile(B, 3, Set.of(Interest.FOOD))).reasons())
                .containsExactly(RejectionReason.HARD_PREFERENCE_MISMATCH);
    }

    @Test
    void 모집자가_바라는_조건을_찾는_사람이_못_채워도_뺀다() {
        MatchingCandidate femaleOnlyPost = candidate(POST, B, kyotoB(), wants(Set.of(Gender.FEMALE), null, null, null, null),
                SoftPreferences.NONE, kyotoItems(POST));
        MatchingCriteria open = criteria(HardConstraints.NONE, SoftPreferences.NONE);

        assertThat(evaluate(context(profile(A, Gender.MALE, null, null), open), femaleOnlyPost).reasons())
                .containsExactly(RejectionReason.HARD_PREFERENCE_MISMATCH);
        assertThat(evaluate(context(profile(A, Gender.FEMALE, null, null), open), femaleOnlyPost).passed()).isTrue();
    }

    @Test
    void 모집자가_선호를_비워_두면_속도는_본인_속도로_예산은_0원부터_최대_예산으로_채운다() {
        MatchingCandidate candidate = candidate(POST, B, kyotoB(), hard(120_000L, null), SoftPreferences.NONE, kyotoItems(POST));

        FilterDecision decision = evaluate(context(kyotoA(), criteria(HardConstraints.NONE, SoftPreferences.NONE)), candidate);

        assertThat(decision.hostEffectivePreferences().preferredPace()).isEqualTo(4);
        assertThat(decision.hostEffectivePreferences().preferredBudget()).isEqualTo(new BudgetRange(0L, 120_000L));
    }
}
