package com.ssafy.mapmates.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ssafy.mapmates.dto.match.CandidateItemRow;
import com.ssafy.mapmates.dto.match.CandidatePostRow;
import com.ssafy.mapmates.dto.match.MatchRunRequest;
import com.ssafy.mapmates.dto.match.OccupiedRow;
import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.Destination;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.OccupiedSchedule;
import com.ssafy.mapmates.matching.model.Purpose;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TimeWindow;
import com.ssafy.mapmates.matching.model.TravelProfile;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** DB 에서 읽은 줄과 요청 값을 매칭 엔진의 입력으로 바꾼다. DB 와 HTTP 를 모른다. */
final class MatchSnapshotAssembler {
    private static final String KRW = "KRW";

    private MatchSnapshotAssembler() {}

    /** 요청 값이 엔진 규칙에 맞지 않으면 IllegalArgumentException 이 난다. */
    static MatchingCriteria criteria(MatchRunRequest.Criteria c) {
        List<Destination> destinations = c.destinations().stream()
                .map(d -> new Destination(d.countryCode().toUpperCase(), d.cityId(), d.areaCode(), d.siGunGuCode())).toList();
        List<TimeWindow> windows = c.availableWindows().stream()
                .map(w -> new TimeWindow(w.start().toInstant(), w.end().toInstant(),
                        w.timeZone() == null || w.timeZone().isBlank() ? w.start().getOffset() : zone(w.timeZone())))
                .toList();

        MatchRunRequest.Hard h = c.hardConstraints();
        HardConstraints hard = h == null ? HardConstraints.NONE
                : new HardConstraints(h.maxBudgetKrw(), h.minSharedMinutes(), h.allowedPartnerGenders(), h.allowedPartnerPurposes(),
                        h.requiredPartnerInterests(), h.minPartnerAge(), h.maxPartnerAge(), h.allowedPartnerSmoking());
        MatchRunRequest.Soft s = c.softPreferences();
        SoftPreferences soft = s == null ? SoftPreferences.NONE
                : new SoftPreferences(s.preferredPace(),
                        s.preferredBudget() == null || (s.preferredBudget().minKrw() == null && s.preferredBudget().maxKrw() == null)
                                ? null : new BudgetRange(s.preferredBudget().minKrw(), s.preferredBudget().maxKrw()),
                        s.preferredInterests(), s.preferredStartTime());
        return new MatchingCriteria(destinations, windows, c.declaredPurpose(), hard, soft, Set.of(), Set.of(), true);
    }

    static ZoneId zone(String timeZone) {
        try {
            return ZoneId.of(timeZone);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Unknown time zone: " + timeZone);
        }
    }

    static TravelProfile profile(Member m) {
        return profile(m.getId(), m.getPace(), m.getInterests(), m.getGender(), m.getBirthYear(), m.getSmoking());
    }

    private static TravelProfile profile(int memberId, Integer pace, String interestsJson, String gender, Integer birthYear,
            Boolean smoking) {
        Integer safePace = pace != null && pace >= 1 && pace <= 5 ? pace : null;
        return new TravelProfile(memberId, safePace, interests(interestsJson), enumOf(Gender.class, gender), birthYear, smoking);
    }

    /** 성향을 저장하지 않았으면 null 이다. 엔진은 이를 "모름"으로 본다. */
    private static Set<Interest> interests(String json) {
        if (json == null) return null;
        Set<Interest> result = EnumSet.noneOf(Interest.class);
        for (String code : MemberMapping.parseInterests(json)) {
            Interest interest = enumOf(Interest.class, code);
            if (interest != null) result.add(interest);
        }
        return result;
    }

    static List<MatchingCandidate> candidates(List<CandidatePostRow> posts, List<CandidateItemRow> items, ObjectMapper json) {
        Map<Integer, List<RecruitableItem>> itemsByPost = new HashMap<>();
        for (CandidateItemRow row : items) {
            itemsByPost.computeIfAbsent(row.getPostId(), k -> new ArrayList<>()).add(item(row));
        }
        List<MatchingCandidate> result = new ArrayList<>();
        for (CandidatePostRow p : posts) {
            HardConstraints hard = new HardConstraints(
                    p.getMaxBudgetKrw() == null ? null : p.getMaxBudgetKrw().longValue(), null,
                    enumOf(Gender.class, p.getPreferredGender()) == null ? null : Set.of(Gender.valueOf(p.getPreferredGender())),
                    null, null, null, null, null);
            result.add(new MatchingCandidate(p.getPostId(), p.getPlanId(), p.getHostId(), p.getTitle(), p.getStatus(),
                    Member.ACTIVE.equals(p.getHostAccountStatus()), instant(p.getDeadlineAtUtc()),
                    enumOf(Purpose.class, p.getPurpose()),
                    profile(p.getHostId(), p.getHostPace(), p.getHostInterests(), p.getHostGender(), p.getHostBirthYear(),
                            p.getHostSmoking()),
                    hard, softPreferences(p.getSoftPreferences(), json),
                    itemsByPost.getOrDefault(p.getPostId(), List.of())));
        }
        return result;
    }

    private static RecruitableItem item(CandidateItemRow row) {
        // 구군 코드는 시도 없이 쓸 수 없다
        Integer siGunGu = row.getAreaCode() == null ? null : row.getSiGunGuCode();
        // 원화가 아닌 비용은 환산 기준이 없어 "모름"으로 본다
        boolean costKnown = row.isCostKnown() && KRW.equals(row.getCurrency());
        return new RecruitableItem(row.getPostId(), row.getPlanItemId(), row.getPlanId(), row.getPlaceName(),
                new Destination(row.getCountryCode(), row.getCityId(), row.getAreaCode(), siGunGu),
                instant(row.getStartAtUtc()), instant(row.getEndAtUtc()), zoneOrSeoul(row.getTimeZone()),
                costKnown ? row.getCost() : null, costKnown, true, row.isOpen());
    }

    /**
     * 모집글의 선호 조건(mate_posts.soft_preferences). 요청의 softPreferences 와 같은 이름을 쓴다고 본다.
     * 읽지 못하는 값은 건너뛴다. 모집글 하나가 잘못됐다고 검색 전체가 실패하면 안 된다.
     */
    static SoftPreferences softPreferences(String text, ObjectMapper json) {
        if (text == null || text.isBlank()) return SoftPreferences.NONE;
        try {
            JsonNode node = json.readTree(text);
            JsonNode paceNode = node.get("preferredPace");
            Integer pace = paceNode != null && paceNode.isInt() && paceNode.asInt() >= 1 && paceNode.asInt() <= 5
                    ? paceNode.asInt() : null;

            BudgetRange budget = null;
            JsonNode budgetNode = node.get("preferredBudget");
            if (budgetNode != null && budgetNode.isObject()) {
                Long min = longOf(budgetNode.get("minKrw"));
                Long max = longOf(budgetNode.get("maxKrw"));
                if ((min != null || max != null) && (min == null || max == null || max >= min)) budget = new BudgetRange(min, max);
            }

            Set<Interest> interests = EnumSet.noneOf(Interest.class);
            JsonNode interestNode = node.get("preferredInterests");
            if (interestNode != null && interestNode.isArray()) {
                for (JsonNode one : interestNode) {
                    Interest interest = enumOf(Interest.class, one.asString(null));
                    if (interest != null) interests.add(interest);
                }
            }

            LocalTime start = null;
            JsonNode startNode = node.get("preferredStartTime");
            if (startNode != null && startNode.isString()) start = timeOrNull(startNode.asString());

            return new SoftPreferences(pace, budget, interests, start);
        } catch (RuntimeException e) {
            return SoftPreferences.NONE;
        }
    }

    private static LocalTime timeOrNull(String text) {
        try {
            return LocalTime.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Long longOf(JsonNode node) {
        return node != null && node.isNumber() && node.asLong() >= 0 ? node.asLong() : null;
    }

    static Map<Integer, List<OccupiedSchedule>> occupiedByMember(List<OccupiedRow> rows) {
        Map<Integer, List<OccupiedSchedule>> result = new HashMap<>();
        for (OccupiedRow r : rows) {
            OccupiedSchedule schedule = new OccupiedSchedule(r.getApplicationId(), r.getHostId(), r.getGuestId(), r.getPlanItemId(),
                    instant(r.getStartAtUtc()), instant(r.getEndAtUtc()));
            result.computeIfAbsent(r.getHostId(), k -> new ArrayList<>()).add(schedule);
            result.computeIfAbsent(r.getGuestId(), k -> new ArrayList<>()).add(schedule);
        }
        return result;
    }

    static Instant instant(LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }

    private static ZoneId zoneOrSeoul(String timeZone) {
        try {
            return ZoneId.of(timeZone);
        } catch (RuntimeException e) {
            return ZoneId.of("Asia/Seoul");
        }
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String name) {
        if (name == null) return null;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
