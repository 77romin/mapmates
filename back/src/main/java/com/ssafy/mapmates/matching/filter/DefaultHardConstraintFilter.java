package com.ssafy.mapmates.matching.filter;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.ssafy.mapmates.matching.model.FilterDecision;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.MatchingCandidate;
import com.ssafy.mapmates.matching.model.MatchingContext;
import com.ssafy.mapmates.matching.model.MatchingCriteria;
import com.ssafy.mapmates.matching.model.OccupiedSchedule;
import com.ssafy.mapmates.matching.model.Purpose;
import com.ssafy.mapmates.matching.model.RecruitableItem;
import com.ssafy.mapmates.matching.model.RejectionReason;
import com.ssafy.mapmates.matching.model.TravelProfile;
import com.ssafy.mapmates.matching.policy.PreferenceDefaults;

/**
 * 필수 조건 필터 (HC-01~HC-15). DB 나 LLM 을 부르지 않는 순수 계산이다.
 * SQL 후보 검색은 넓게 가져오고, 여기서 모든 조건을 다시 정확히 본다.
 * 확인할 수 없는 필수 조건은 충족한 것으로 치지 않는다.
 */
public final class DefaultHardConstraintFilter implements HardConstraintFilter {
    private static final String OPEN = "OPEN";

    @Override
    public FilterDecision evaluate(MatchingContext context, MatchingCandidate candidate) {
        Set<RejectionReason> reasons = EnumSet.noneOf(RejectionReason.class);
        MatchingCriteria criteria = context.effectiveCriteria();

        // 후보 단위: 모집글과 관계
        if (candidate.hostMemberId() == context.requesterId()) reasons.add(RejectionReason.SELF_POST);
        if (!candidate.hostActive()) reasons.add(RejectionReason.MEMBER_INACTIVE);
        if (!OPEN.equals(candidate.postStatus())) reasons.add(RejectionReason.POST_CLOSED);
        if (candidate.deadline() != null && !candidate.deadline().isAfter(context.snapshotAt())) {
            reasons.add(RejectionReason.POST_EXPIRED);
        }
        if (context.blockedHostIds().contains(candidate.hostMemberId())) reasons.add(RejectionReason.BLOCKED_RELATION);
        if (context.activeApplicationPostIds().contains(candidate.postId())) reasons.add(RejectionReason.DUPLICATE_APPLICATION);
        if (candidate.hostProfile() == null) reasons.add(RejectionReason.INVALID_DATA);
        if (!reasons.isEmpty()) return FilterDecision.rejected(reasons);

        // 일정 단위: 함께할 수 있는 일정만 남긴다
        List<RecruitableItem> matched = selectItems(context, candidate, reasons);
        if (matched.isEmpty()) {
            reasons.add(RejectionReason.NO_ELIGIBLE_ITEMS);
            return FilterDecision.rejected(reasons);
        }
        // 여기부터는 후보 전체를 가르는 조건이다. 일정 단위에서 모은 이유는 통과한 후보에는 남기지 않는다.
        reasons.clear();

        long matchedMinutes = 0;
        long totalCost = 0;
        boolean costKnown = true;
        for (RecruitableItem item : matched) {
            matchedMinutes += Duration.between(item.start(), item.end()).toMinutes();
            if (item.costKnown() && item.costKrw() != null) totalCost += item.costKrw();
            else costKnown = false;
        }
        Long estimatedCost = costKnown ? totalCost : null;

        HardConstraints mine = criteria.hardConstraints();
        HardConstraints theirs = candidate.postHardConstraints();

        // 최소 동행 시간: 양쪽 요구 가운데 큰 값. 비워 두면 제한이 없다.
        long required = Math.max(orZero(mine.minSharedMinutes()), orZero(theirs.minSharedMinutes()));
        if (matchedMinutes < required) reasons.add(RejectionReason.MIN_DURATION_NOT_MET);

        // 최대 허용 예산: 양쪽 모두 지켜야 한다. 비용을 모르면 지켰다고 증명할 수 없어 뺀다.
        for (Long max : new Long[] { mine.maxBudgetKrw(), theirs.maxBudgetKrw() }) {
            if (max == null) continue;
            if (estimatedCost == null) reasons.add(RejectionReason.BUDGET_UNKNOWN);
            else if (estimatedCost > max) reasons.add(RejectionReason.BUDGET_EXCEEDED);
        }

        // 상대에게 바라는 필수 조건: 양방향 모두 충족해야 한다
        int year = context.snapshotAt().atZone(ZoneOffset.UTC).getYear();
        checkPartner(mine, candidate.hostProfile(), candidate.purpose(), year, reasons);
        checkPartner(theirs, context.requesterProfile(), criteria.declaredPurpose(), year, reasons);

        if (!reasons.isEmpty()) return FilterDecision.rejected(reasons);
        return FilterDecision.passed(matched, matchedMinutes, estimatedCost,
                PreferenceDefaults.apply(candidate.postSoftPreferences(), theirs, candidate.hostProfile()));
    }

    private List<RecruitableItem> selectItems(MatchingContext context, MatchingCandidate candidate, Set<RejectionReason> reasons) {
        MatchingCriteria criteria = context.effectiveCriteria();
        List<OccupiedSchedule> occupied = new ArrayList<>(context.occupiedOf(context.requesterId()));
        occupied.addAll(context.occupiedOf(candidate.hostMemberId()));

        List<RecruitableItem> selected = new ArrayList<>();
        for (RecruitableItem item : candidate.recruitableItems()) {
            if (item.start() == null || item.end() == null || !item.end().isAfter(item.start()) || item.location() == null
                    || (item.costKnown() && item.costKrw() != null && item.costKrw() < 0)) {
                reasons.add(RejectionReason.INVALID_DATA);
                continue;
            }
            if (!item.publicItem()) continue;
            // 이미 시작했거나 지난 일정은 함께할 수 없다
            if (!item.start().isAfter(context.snapshotAt())) {
                reasons.add(RejectionReason.TIME_MISMATCH);
                continue;
            }
            // 정원이 찬 일정은 open 이 아니다 (D45)
            if (!item.open() || context.occupiedPlanItemIds().contains(item.planItemId())) {
                reasons.add(RejectionReason.SLOT_FULL);
                continue;
            }
            if (!criteria.destinations().isEmpty()
                    && criteria.destinations().stream().noneMatch(d -> d.covers(item.location()))) {
                reasons.add(RejectionReason.LOCATION_MISMATCH);
                continue;
            }
            if (!criteria.availableWindows().isEmpty()
                    && criteria.availableWindows().stream().noneMatch(w -> w.contains(item.start(), item.end()))) {
                reasons.add(RejectionReason.TIME_MISMATCH);
                continue;
            }
            if (occupied.stream().anyMatch(o -> o.planItemId() != item.planItemId() && o.overlaps(item.start(), item.end()))) {
                reasons.add(RejectionReason.SCHEDULE_CONFLICT);
                continue;
            }
            selected.add(item);
        }

        // 고른 일정끼리 시간이 겹치면 동행 시간을 두 번 세게 된다. 먼저 시작하는 일정만 남긴다.
        selected.sort(Comparator.comparing(RecruitableItem::start).thenComparingInt(RecruitableItem::planItemId));
        List<RecruitableItem> result = new ArrayList<>();
        for (RecruitableItem item : selected) {
            if (!result.isEmpty() && item.start().isBefore(result.get(result.size() - 1).end())) {
                reasons.add(RejectionReason.INVALID_DATA);
                continue;
            }
            result.add(item);
        }
        return result;
    }

    /** wants 의 조건을 partner 가 채우는지 본다. 판단할 정보가 없으면 채웠다고 보지 않는다. */
    private void checkPartner(HardConstraints wants, TravelProfile partner, Purpose partnerPurpose, int currentYear,
            Set<RejectionReason> reasons) {
        if (!wants.allowedPartnerGenders().isEmpty()) {
            if (partner.declaredGender() == null) reasons.add(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
            else if (!wants.allowedPartnerGenders().contains(partner.declaredGender())) reasons.add(RejectionReason.HARD_PREFERENCE_MISMATCH);
        }
        if (!wants.allowedPartnerPurposes().isEmpty()) {
            if (partnerPurpose == null) reasons.add(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
            else if (!wants.allowedPartnerPurposes().contains(partnerPurpose)) reasons.add(RejectionReason.HARD_PREFERENCE_MISMATCH);
        }
        if (!wants.requiredPartnerInterests().isEmpty()) {
            if (partner.actualInterests() == null) reasons.add(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
            else if (!partner.actualInterests().containsAll(wants.requiredPartnerInterests())) reasons.add(RejectionReason.HARD_PREFERENCE_MISMATCH);
        }
        if (wants.minPartnerAge() != null || wants.maxPartnerAge() != null) {
            if (partner.birthYear() == null) {
                reasons.add(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
            } else {
                // 생일을 받지 않으므로 연 나이(올해 - 출생연도)로 본다
                int age = currentYear - partner.birthYear();
                if ((wants.minPartnerAge() != null && age < wants.minPartnerAge())
                        || (wants.maxPartnerAge() != null && age > wants.maxPartnerAge())) {
                    reasons.add(RejectionReason.HARD_PREFERENCE_MISMATCH);
                }
            }
        }
        if (!wants.allowedPartnerSmoking().isEmpty()) {
            if (partner.smoking() == null) reasons.add(RejectionReason.REQUIRED_ATTRIBUTE_UNKNOWN);
            else if (!wants.allowedPartnerSmoking().contains(partner.smoking())) reasons.add(RejectionReason.HARD_PREFERENCE_MISMATCH);
        }
    }

    private static long orZero(Integer value) {
        return value == null ? 0 : value;
    }
}
