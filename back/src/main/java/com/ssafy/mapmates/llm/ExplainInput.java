package com.ssafy.mapmates.llm;

import java.util.List;

/** 추천 하나의 이유 설명 입력 (LLM 설계 3-1). 점수·순위·성별·나이·모집자의 비공개 선호는 넣지 않는다. */
public record ExplainInput(int postId, String postTitle, List<Item> items, long matchedMinutes, Long estimatedCostKrw,
        List<ExplainFact> facts) {
    /** localTime 은 여행지 현지 시각 "MM-dd HH:mm-HH:mm" 이다. */
    public record Item(String placeName, String localTime) {
    }
}
