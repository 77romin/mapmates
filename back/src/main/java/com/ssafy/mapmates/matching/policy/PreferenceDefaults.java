package com.ssafy.mapmates.matching.policy;

import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.HardConstraints;
import com.ssafy.mapmates.matching.model.SoftPreferences;
import com.ssafy.mapmates.matching.model.TravelProfile;

/**
 * 비워 둔 선호의 기본값 (D41).
 * 선호 속도는 자기 속도, 선호 예산은 0원~최대 예산으로 채운다. 관심사와 시작 시간은 채우지 않는다.
 * 여러 번 적용해도 결과가 같다.
 */
public final class PreferenceDefaults {
    private PreferenceDefaults() {}

    public static SoftPreferences apply(SoftPreferences soft, HardConstraints hard, TravelProfile own) {
        Integer pace = soft.preferredPace() != null ? soft.preferredPace() : own.actualPace();
        BudgetRange budget = soft.preferredBudget();
        if (budget == null && hard.maxBudgetKrw() != null) budget = new BudgetRange(0L, hard.maxBudgetKrw());
        return new SoftPreferences(pace, budget, soft.preferredInterests(), soft.preferredStartTime());
    }
}
