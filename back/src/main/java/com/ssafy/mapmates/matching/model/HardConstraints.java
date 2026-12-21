package com.ssafy.mapmates.matching.model;

import java.util.Set;

import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;

/** 어기면 후보에서 빼는 필수 조건. 비워 둔 항목은 제한하지 않는다. */
public record HardConstraints(
        Long maxBudgetKrw,
        Integer minSharedMinutes,
        Set<Gender> allowedPartnerGenders,
        Set<Purpose> allowedPartnerPurposes,
        Set<Interest> requiredPartnerInterests,
        Integer minPartnerAge,
        Integer maxPartnerAge,
        Set<Boolean> allowedPartnerSmoking) {

    public static final HardConstraints NONE = new HardConstraints(null, null, null, null, null, null, null, null);

    public HardConstraints {
        if (maxBudgetKrw != null && maxBudgetKrw < 0) throw new IllegalArgumentException("Invalid max budget");
        if (minSharedMinutes != null && minSharedMinutes < 0) throw new IllegalArgumentException("Invalid min shared minutes");
        if (minPartnerAge != null && maxPartnerAge != null && maxPartnerAge < minPartnerAge) {
            throw new IllegalArgumentException("Invalid partner age range");
        }
        allowedPartnerGenders = allowedPartnerGenders == null ? Set.of() : Set.copyOf(allowedPartnerGenders);
        allowedPartnerPurposes = allowedPartnerPurposes == null ? Set.of() : Set.copyOf(allowedPartnerPurposes);
        requiredPartnerInterests = requiredPartnerInterests == null ? Set.of() : Set.copyOf(requiredPartnerInterests);
        allowedPartnerSmoking = allowedPartnerSmoking == null ? Set.of() : Set.copyOf(allowedPartnerSmoking);
    }

    /** 최대 예산만 있는 조건. */
    public static HardConstraints maxBudget(Long maxBudgetKrw) {
        return new HardConstraints(maxBudgetKrw, null, null, null, null, null, null, null);
    }
}
