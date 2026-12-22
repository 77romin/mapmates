package com.ssafy.mapmates.llm;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.ssafy.mapmates.dto.match.CriteriaExtractResponse.FieldSource;
import com.ssafy.mapmates.dto.match.MatchRunRequest;
import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.matching.model.Purpose;

/**
 * LLM 초안을 검증해 E2 조건으로 바꾼다 (LLM 설계 1-4).
 * 원문에 없는 값과 목록 밖 코드는 지우고, 해석하지 못한 칸은 unresolvedFields 에 남긴다. 지어낸 값이 검색에 들어가지 않게 한다.
 * 선호 기본값(D41)은 여기서 채우지 않는다. 엔진이 검색할 때 채운다.
 */
public final class CriteriaDraftConverter {
    static final long MAX_BUDGET_KRW = 10_000_000L;
    static final int MAX_QUESTIONS = 3;
    static final String KOREA = "KR";
    static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    /** 장소 이름을 DB 의 지역으로 바꾼다. 못 찾으면 null. */
    public interface PlaceResolver {
        Resolved resolve(String countryCode, String placeName);
    }

    /** 찾은 지역. 국내는 areaCode(·siGunGuCode), 해외는 cityId. timeZone 은 그 지역의 시간대다. */
    public record Resolved(String countryCode, Integer cityId, Integer areaCode, Integer siGunGuCode, String timeZone) {
    }

    public record Result(MatchRunRequest.Criteria criteria, List<FieldSource> fieldSources, List<String> questions) {
    }

    private final PlaceResolver places;

    public CriteriaDraftConverter(PlaceResolver places) {
        this.places = places;
    }

    public Result convert(CriteriaDraft draft, String queryText, LocalDate today) {
        Set<String> unresolved = new LinkedHashSet<>();
        List<FieldSource> sources = verifiedSources(draft.fieldSources(), queryText);
        List<String> questions = new ArrayList<>();

        // ---- 여행지 ----
        List<MatchRunRequest.Place> destinations = new ArrayList<>();
        ZoneId zone = null;
        for (CriteriaDraft.Place p : nullSafe(draft.destinations())) {
            if (p == null || isBlank(p.placeName()) || !inText(p.placeName(), queryText)) continue;
            Resolved r = places.resolve(upper(p.countryCode()), p.placeName().trim());
            if (r == null) {
                unresolved.add("destinations");
                continue;
            }
            MatchRunRequest.Place place = new MatchRunRequest.Place(r.countryCode(), r.cityId(), r.areaCode(), r.siGunGuCode());
            if (!destinations.contains(place)) destinations.add(place);
            if (zone == null) zone = zone(r.timeZone(), r.countryCode());
        }
        if (destinations.isEmpty() && !unresolved.contains("destinations")) questions.add("어디로 가시나요?");
        if (zone == null) zone = KOREA_ZONE;

        // ---- 날짜 ----
        List<MatchRunRequest.Window> windows = new ArrayList<>();
        if (has(sources, "dates")) {
            for (CriteriaDraft.Day d : nullSafe(draft.dates())) {
                MatchRunRequest.Window w = window(d, zone, today);
                if (w == null) unresolved.add("dates");
                else if (!windows.contains(w)) windows.add(w);
            }
        }
        if (windows.isEmpty() && !unresolved.contains("dates")) questions.add("언제 가시나요?");

        // ---- 목적 ----
        Purpose purpose = null;
        if (draft.declaredPurpose() != null && has(sources, "declaredPurpose")) {
            purpose = parse(Purpose.class, draft.declaredPurpose());
            if (purpose == null) unresolved.add("declaredPurpose");
        }

        // ---- 예산 ----
        Long maxBudget = null;
        MatchRunRequest.Budget preferredBudget = null;
        CriteriaDraft.Budget budget = draft.budget();
        if (budget != null && has(sources, "budget")) {
            Long amount = budget.amountKrw();
            String kind = upper(budget.kind());
            if (amount == null || amount < 1 || amount > MAX_BUDGET_KRW || kind == null) {
                unresolved.add("budget");
            } else if (kind.equals("MAX")) {
                maxBudget = amount;
            } else if (kind.equals("APPROX")) {
                // "정도"는 사람마다 폭이 달라 거르지 않고 선호 범위(±20%)로만 쓴다. 확인 화면에서 고칠 수 있다
                preferredBudget = new MatchRunRequest.Budget(roundThousand(amount * 0.8), roundThousand(amount * 1.2));
            } else if (kind.equals("MIN")) {
                preferredBudget = new MatchRunRequest.Budget(amount, null);
            } else {
                unresolved.add("budget");
            }
        }

        // ---- 필수 조건 ----
        CriteriaDraft.Hard hard = draft.hard() == null ? new CriteriaDraft.Hard(null, null, null, null) : draft.hard();
        Integer minShared = null;
        if (hard.minSharedMinutes() != null && has(sources, "hard.minSharedMinutes")) {
            if (hard.minSharedMinutes() >= 1 && hard.minSharedMinutes() <= 24 * 60) minShared = hard.minSharedMinutes();
            else unresolved.add("hard.minSharedMinutes");
        }
        Set<Gender> genders = codes(Gender.class, hard.allowedPartnerGenders(), "hard.allowedPartnerGenders", sources, unresolved);
        Set<Purpose> purposes = codes(Purpose.class, hard.allowedPartnerPurposes(), "hard.allowedPartnerPurposes", sources, unresolved);
        Set<Interest> required = codes(Interest.class, hard.requiredPartnerInterests(), "hard.requiredPartnerInterests", sources, unresolved);

        // ---- 선호 ----
        CriteriaDraft.Soft soft = draft.soft() == null ? new CriteriaDraft.Soft(null, null, null) : draft.soft();
        Integer pace = null;
        if (soft.preferredPace() != null && has(sources, "soft.preferredPace")) {
            if (soft.preferredPace() >= 1 && soft.preferredPace() <= 5) pace = soft.preferredPace();
            else unresolved.add("soft.preferredPace");
        }
        Set<Interest> interests = codes(Interest.class, soft.preferredInterests(), "soft.preferredInterests", sources, unresolved);
        LocalTime startTime = null;
        if (!isBlank(soft.preferredStartTime()) && has(sources, "soft.preferredStartTime")) {
            startTime = time(soft.preferredStartTime());
            if (startTime == null) unresolved.add("soft.preferredStartTime");
        }

        // LLM 이 해석하지 못했다고 한 칸 가운데 아는 이름만 남긴다
        for (String field : nullSafe(draft.unresolved())) {
            if (field != null && FIELDS.contains(field.trim())) unresolved.add(field.trim());
        }
        // 지운 값의 구절은 보여 주지 않는다
        List<FieldSource> kept = new ArrayList<>();
        for (FieldSource s : sources) {
            if (kept(s.field(), destinations, windows, purpose, maxBudget, preferredBudget, minShared, genders, purposes, required,
                    pace, interests, startTime)) kept.add(s);
        }
        for (String q : nullSafe(draft.questions())) {
            if (questions.size() >= MAX_QUESTIONS) break;
            if (!isBlank(q) && q.length() <= 100 && !questions.contains(q.trim())) questions.add(q.trim());
        }
        while (questions.size() > MAX_QUESTIONS) questions.remove(questions.size() - 1);

        MatchRunRequest.Criteria criteria = new MatchRunRequest.Criteria(destinations, windows, purpose,
                new MatchRunRequest.Hard(maxBudget, minShared, genders, purposes, required, null, null, null),
                new MatchRunRequest.Soft(pace, preferredBudget, interests, startTime),
                List.copyOf(unresolved), false);
        return new Result(criteria, kept, questions);
    }

    /** 초안이 쓸 수 있는 칸 이름. unresolved 와 fieldSources 의 field 는 이 가운데 하나여야 한다. */
    static final Set<String> FIELDS = Set.of("destinations", "dates", "declaredPurpose", "budget", "hard.minSharedMinutes",
            "hard.allowedPartnerGenders", "hard.allowedPartnerPurposes", "hard.requiredPartnerInterests", "soft.preferredPace",
            "soft.preferredInterests", "soft.preferredStartTime");

    // ---- 원문 대조 ----

    /** 원문에 실제로 있는 구절만 남긴다. 띄어쓰기 차이는 봐준다. */
    static List<FieldSource> verifiedSources(List<CriteriaDraft.Source> raw, String queryText) {
        List<FieldSource> out = new ArrayList<>();
        for (CriteriaDraft.Source s : nullSafe(raw)) {
            if (s == null || s.field() == null || isBlank(s.text())) continue;
            String field = s.field().trim();
            if (!FIELDS.contains(field) || !inText(s.text(), queryText)) continue;
            FieldSource fs = new FieldSource(field, s.text().trim());
            if (!out.contains(fs)) out.add(fs);
        }
        return out;
    }

    static boolean inText(String phrase, String queryText) {
        String p = squash(phrase);
        return !p.isEmpty() && squash(queryText).contains(p);
    }

    private static String squash(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static boolean has(List<FieldSource> sources, String field) {
        return sources.stream().anyMatch(s -> s.field().equals(field));
    }

    private static boolean kept(String field, List<MatchRunRequest.Place> destinations, List<MatchRunRequest.Window> windows,
            Purpose purpose, Long maxBudget, MatchRunRequest.Budget preferredBudget, Integer minShared, Set<Gender> genders,
            Set<Purpose> purposes, Set<Interest> required, Integer pace, Set<Interest> interests, LocalTime startTime) {
        return switch (field) {
            case "destinations" -> !destinations.isEmpty();
            case "dates" -> !windows.isEmpty();
            case "declaredPurpose" -> purpose != null;
            case "budget" -> maxBudget != null || preferredBudget != null;
            case "hard.minSharedMinutes" -> minShared != null;
            case "hard.allowedPartnerGenders" -> !genders.isEmpty();
            case "hard.allowedPartnerPurposes" -> !purposes.isEmpty();
            case "hard.requiredPartnerInterests" -> !required.isEmpty();
            case "soft.preferredPace" -> pace != null;
            case "soft.preferredInterests" -> !interests.isEmpty();
            case "soft.preferredStartTime" -> startTime != null;
            default -> false;
        };
    }

    // ---- 값 바꾸기 ----

    /** 하루를 여행지 현지 시각의 [시작, 끝) 으로. 오늘부터 1년 안의 날짜만 받는다. */
    static MatchRunRequest.Window window(CriteriaDraft.Day day, ZoneId zone, LocalDate today) {
        if (day == null || isBlank(day.date())) return null;
        LocalDate date;
        try {
            date = LocalDate.parse(day.date().trim());
        } catch (DateTimeException e) {
            return null;
        }
        if (date.isBefore(today) || date.isAfter(today.plusYears(1))) return null;
        LocalTime start = isBlank(day.startTime()) ? LocalTime.MIDNIGHT : time(day.startTime());
        LocalTime end = isBlank(day.endTime()) ? null : time(day.endTime());
        if (start == null || (!isBlank(day.endTime()) && end == null)) return null;
        ZonedDateTime from = date.atTime(start).atZone(zone);
        ZonedDateTime to = end == null ? date.plusDays(1).atStartOfDay(zone) : date.atTime(end).atZone(zone);
        if (!to.isAfter(from)) return null;
        return new MatchRunRequest.Window(from.toOffsetDateTime(), to.toOffsetDateTime(), zone.getId());
    }

    private static <E extends Enum<E>> Set<E> codes(Class<E> type, List<String> raw, String field, List<FieldSource> sources,
            Set<String> unresolved) {
        Set<E> out = EnumSet.noneOf(type);
        if (raw == null || raw.isEmpty()) return out;
        if (!has(sources, field)) return out;
        for (String code : raw) {
            E value = parse(type, code);
            if (value == null) unresolved.add(field);
            else out.add(value);
        }
        return out;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String code) {
        if (isBlank(code)) return null;
        try {
            return Enum.valueOf(type, code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static LocalTime time(String s) {
        try {
            return LocalTime.parse(s.trim().length() == 4 ? "0" + s.trim() : s.trim());
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static ZoneId zone(String timeZone, String countryCode) {
        if (!isBlank(timeZone)) {
            try {
                return ZoneId.of(timeZone);
            } catch (DateTimeException e) {
                // 아래 기본값으로
            }
        }
        return KOREA.equals(countryCode) ? KOREA_ZONE : null;
    }

    private static long roundThousand(double krw) {
        return Math.round(krw / 1000.0) * 1000L;
    }

    private static String upper(String s) {
        return isBlank(s) ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
