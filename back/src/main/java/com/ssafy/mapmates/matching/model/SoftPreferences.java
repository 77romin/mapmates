package com.ssafy.mapmates.matching.model;

import java.time.LocalTime;
import java.util.Set;

import com.ssafy.mapmates.dto.member.Interest;

/** 점수로 반영하는 선호. 비워 둔 항목은 점수에서 빠진다(0점이 아니다). */
public record SoftPreferences(
        Integer preferredPace,
        BudgetRange preferredBudget,
        Set<Interest> preferredInterests,
        LocalTime preferredStartTime) {

    public static final SoftPreferences NONE = new SoftPreferences(null, null, null, null);

    public SoftPreferences {
        if (preferredPace != null && (preferredPace < 1 || preferredPace > 5)) {
            throw new IllegalArgumentException("Pace must be between 1 and 5");
        }
        preferredInterests = preferredInterests == null ? Set.of() : Set.copyOf(preferredInterests);
    }
}
