package com.ssafy.mapmates.matching.scoring;

import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;

/** 항목 하나를 0~1 로 점수화한다. 비교할 정보가 없으면 0 이 아니라 score 가 null 인 결과를 준다. */
public interface CriterionScorer {
    Factor factor();

    FactorScore score(ScoringInput input);
}
