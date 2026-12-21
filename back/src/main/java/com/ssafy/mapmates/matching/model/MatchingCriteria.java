package com.ssafy.mapmates.matching.model;

import java.util.List;
import java.util.Set;

/** 사용자가 확인한 검색 조건. LLM 이 뽑은 초안의 원문 구절과 질문은 여기에 싣지 않는다. */
public record MatchingCriteria(
        List<Destination> destinations,
        List<TimeWindow> availableWindows,
        Purpose declaredPurpose,
        HardConstraints hardConstraints,
        SoftPreferences softPreferences,
        Set<Factor> ignoredSoftFactors,
        Set<String> unresolvedFields,
        boolean confirmed) {

    public MatchingCriteria {
        destinations = destinations == null ? List.of() : List.copyOf(destinations);
        availableWindows = availableWindows == null ? List.of() : List.copyOf(availableWindows);
        hardConstraints = hardConstraints == null ? HardConstraints.NONE : hardConstraints;
        softPreferences = softPreferences == null ? SoftPreferences.NONE : softPreferences;
        ignoredSoftFactors = ignoredSoftFactors == null ? Set.of() : Set.copyOf(ignoredSoftFactors);
        unresolvedFields = unresolvedFields == null ? Set.of() : Set.copyOf(unresolvedFields);
    }
}
