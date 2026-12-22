package com.ssafy.mapmates.llm;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 이유 설명 (LLM 설계 3-2). LLM 응답을 읽을 때와 템플릿을 만들 때 같은 모양을 쓴다.
 * point.kind 는 MATCH, ADJUST(미리 이야기할 점), UNKNOWN 이다. factIds 는 문장의 근거다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Explanation(Integer postId, String summary, List<Point> points) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Point(String kind, List<String> factIds, String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Batch(List<Explanation> explanations) {
    }
}
