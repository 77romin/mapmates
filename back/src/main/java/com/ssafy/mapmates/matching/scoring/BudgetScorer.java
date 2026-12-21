package com.ssafy.mapmates.matching.scoring;

import java.util.LinkedHashMap;
import java.util.Map;

import com.ssafy.mapmates.matching.model.BudgetRange;
import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.ReasonCode;

/**
 * 예산: 함께할 일정의 1인당 예상 비용이 선호 범위에서 얼마나 벗어났는가.
 * max(0, 1 - 범위와의 거리 / max(상한, 1)). 최대 허용 예산은 필수 조건 필터가 이미 걸렀다.
 * 상대의 경제력을 재는 점수가 아니다.
 */
public final class BudgetScorer implements CriterionScorer {

    @Override
    public Factor factor() {
        return Factor.BUDGET;
    }

    @Override
    public FactorScore score(ScoringInput input) {
        double weight = input.policy().weight(Factor.BUDGET);
        BudgetRange range = input.evaluatorPreferences().preferredBudget();
        Long cost = input.sharedSchedule().estimatedCostKrw();
        if (range == null || (range.minKrw() == null && range.maxKrw() == null)) {
            return FactorScore.unknown(Factor.BUDGET, input.direction(), weight, ReasonCode.BUDGET_UNKNOWN, "PREFERENCE");
        }
        if (cost == null) return FactorScore.unknown(Factor.BUDGET, input.direction(), weight, ReasonCode.BUDGET_UNKNOWN, "SCHEDULE");

        long lower = range.minKrw() == null ? 0 : range.minKrw();
        Long upper = range.maxKrw();
        long under = Math.max(0, lower - cost);
        long over = upper == null ? 0 : Math.max(0, cost - upper);
        // 상한을 비워 두면 하한을 기준으로 정규화한다
        double scale = Math.max(upper == null ? lower : upper, 1);
        double score = Math.max(0.0, 1.0 - (under + over) / scale);

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("estimatedCostKrw", cost);
        ReasonCode code = ReasonCode.BUDGET_IN_RANGE;
        if (over > 0) {
            code = ReasonCode.BUDGET_OVER;
            facts.put("overKrw", over);
        } else if (under > 0) {
            code = ReasonCode.BUDGET_UNDER;
            facts.put("underKrw", under);
        }
        return new FactorScore(Factor.BUDGET, input.direction(), score, weight, code, facts);
    }
}
