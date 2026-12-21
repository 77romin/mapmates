package com.ssafy.mapmates.matching;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.Destination;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.OccupiedSchedule;
import com.ssafy.mapmates.matching.model.Purpose;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TimeWindow;
import com.ssafy.mapmates.matching.model.TravelProfile;
import com.ssafy.mapmates.matching.policy.MatchingPolicy;

/** 설계 문서의 교토 검증 예시를 기준으로 한 테스트 데이터. 시각은 모두 교토 현지 시각으로 적는다. */
final class Fixtures {
    static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    static final Instant NOW = Instant.parse("2026-12-21T00:00:00Z");
    static final Destination KYOTO = new Destination("JP", 101, null, null);
    static final Destination OSAKA = new Destination("JP", 102, null, null);
    static final int A = 1;
    static final int B = 2;

    private Fixtures() {}

    static Instant at(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(TOKYO).toInstant();
    }

    static TimeWindow window(String start, String end) {
        return new TimeWindow(at(start), at(end), TOKYO);
    }

    static RecruitableItem item(int postId, int itemId, Destination where, String start, String end, Integer costKrw) {
        return new RecruitableItem(postId, itemId, postId * 10, "place-" + itemId, where, at(start), at(end), TOKYO,
                costKrw, costKrw != null, true, true);
    }

    static HardConstraints hard(Long maxBudgetKrw, Integer minSharedMinutes) {
        return new HardConstraints(maxBudgetKrw, minSharedMinutes, null, null, null, null, null, null);
    }

    static TravelProfile profile(int memberId, Integer pace, Set<Interest> interests) {
        return new TravelProfile(memberId, pace, interests, null, null, null);
    }

    static TravelProfile profile(int memberId, Gender gender, Integer birthYear, Boolean smoking) {
        return new TravelProfile(memberId, 3, Set.of(Interest.FOOD), gender, birthYear, smoking);
    }

    static MatchingCandidate candidate(int postId, int hostId, TravelProfile host, HardConstraints hard, SoftPreferences soft,
            List<RecruitableItem> items) {
        return new MatchingCandidate(postId, postId * 10, hostId, "post-" + postId, "OPEN", true, null, Purpose.SIGHTSEEING,
                host, hard, soft, items);
    }

    static MatchingCriteria criteria(HardConstraints hard, SoftPreferences soft, TimeWindow... windows) {
        return new MatchingCriteria(List.of(KYOTO), List.of(windows), Purpose.SIGHTSEEING, hard, soft, null, null, true);
    }

    static MatchingContext context(TravelProfile requester, MatchingCriteria criteria) {
        return context(requester, criteria, Set.of(), Set.of(), Map.of(), Set.of());
    }

    static MatchingContext context(TravelProfile requester, MatchingCriteria criteria, Set<Integer> blockedHostIds,
            Set<Integer> activeApplicationPostIds, Map<Integer, List<OccupiedSchedule>> occupied, Set<Integer> occupiedItemIds) {
        return new MatchingContext(requester.memberId(), requester, criteria, NOW, blockedHostIds, activeApplicationPostIds,
                occupied, occupiedItemIds, MatchingPolicy.defaults());
    }

    // ---- 교토 예시 ----

    /** A: 속도 2, 관심사 사진·맛집 */
    static TravelProfile kyotoA() {
        return profile(A, 2, Set.of(Interest.PHOTOGRAPHY, Interest.FOOD));
    }

    /** A 의 조건: 선호 속도 3, 선호 예산 5만~10만, 원하는 관심사 사진·맛집, 선호 시작 09:00, 최소 120분, 최대 10만 */
    static MatchingCriteria kyotoCriteria(TimeWindow... windows) {
        return criteria(hard(100_000L, 120), kyotoSoftA(), windows);
    }

    static SoftPreferences kyotoSoftA() {
        return new SoftPreferences(3, new BudgetRange(50_000L, 100_000L), Set.of(Interest.PHOTOGRAPHY, Interest.FOOD),
                LocalTime.of(9, 0));
    }

    /** B: 속도 4, 관심사 사진·맛집·문화 */
    static TravelProfile kyotoB() {
        return profile(B, 4, Set.of(Interest.PHOTOGRAPHY, Interest.FOOD, Interest.CULTURE));
    }

    /** B 의 선호: 속도 4, 예산 9만~12만, 원하는 관심사 사진·문화, 시작 10:00 */
    static SoftPreferences kyotoSoftB() {
        return new SoftPreferences(4, new BudgetRange(90_000L, 120_000L), Set.of(Interest.PHOTOGRAPHY, Interest.CULTURE),
                LocalTime.of(10, 0));
    }

    /** 니시키 시장 11:00~12:30 3만 + 기온 13:00~15:00 5만 = 210분, 8만 원 */
    static List<RecruitableItem> kyotoItems(int postId) {
        return List.of(
                item(postId, postId * 100 + 1, KYOTO, "2027-03-10T11:00", "2027-03-10T12:30", 30_000),
                item(postId, postId * 100 + 2, KYOTO, "2027-03-10T13:00", "2027-03-10T15:00", 50_000));
    }

    /** B 의 모집글: 최소 90분, 최대 12만 */
    static MatchingCandidate kyotoPost(int postId) {
        return candidate(postId, B, kyotoB(), hard(120_000L, 90), kyotoSoftB(), kyotoItems(postId));
    }
}
