package com.ssafy.mapmates.matching.model;

import java.util.List;

/** 필수 조건을 통과한 후보와 함께할 일정. E0~E3 는 같은 목록을 받아 비교한다. */
public record PreparedCandidate(
        MatchingCandidate candidate,
        List<RecruitableItem> matchedItems,
        long matchedMinutes,
        Long estimatedCostKrw,
        SoftPreferences hostEffectivePreferences) {

    public PreparedCandidate {
        matchedItems = List.copyOf(matchedItems);
    }
}
