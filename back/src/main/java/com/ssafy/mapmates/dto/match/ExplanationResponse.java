package com.ssafy.mapmates.dto.match;

import java.util.List;

/**
 * 추천 이유 설명 (E3). source 는 LLM 또는 TEMPLATE 이다. TEMPLATE 은 summary 가 null 이다.
 * point.kind 는 MATCH(맞는 점), ADJUST(미리 이야기할 점), UNKNOWN(비교하지 못한 점)이다.
 */
public record ExplanationResponse(List<Item> explanations) {
    public record Item(int resultId, String source, String summary, List<Point> points) {
    }

    public record Point(String kind, String text) {
    }
}
