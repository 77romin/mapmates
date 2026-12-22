package com.ssafy.mapmates.llm;

import java.util.Map;

/**
 * 이유 설명에 넘기는 근거 하나 (LLM 설계 3-1). 엔진의 PublicFactorEvidence 에 id(F1…)와 kind 를 붙였다.
 * kind 는 MATCH, DIFFERENCE, UNKNOWN 이다. safeFacts 의 관심사 코드는 한국어 이름으로 바꿔 둔다.
 */
public record ExplainFact(String id, String factor, String direction, String reasonCode, String kind,
        Map<String, Object> safeFacts) {
}
