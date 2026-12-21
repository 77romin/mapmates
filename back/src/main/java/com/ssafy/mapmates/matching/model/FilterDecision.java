package com.ssafy.mapmates.matching.model;

import java.util.List;
import java.util.Set;

public record FilterDecision(
        boolean passed,
        Set<RejectionReason> reasons,
        List<RecruitableItem> matchedItems,
        long matchedMinutes,
        Long estimatedCostKrw,
        SoftPreferences hostEffectivePreferences) {

    public static FilterDecision rejected(Set<RejectionReason> reasons) {
        return new FilterDecision(false, Set.copyOf(reasons), List.of(), 0, null, null);
    }

    public static FilterDecision passed(List<RecruitableItem> items, long minutes, Long costKrw, SoftPreferences hostPreferences) {
        return new FilterDecision(true, Set.of(), List.copyOf(items), minutes, costKrw, hostPreferences);
    }
}
