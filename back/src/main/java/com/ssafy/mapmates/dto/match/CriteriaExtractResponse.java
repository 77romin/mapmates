package com.ssafy.mapmates.dto.match;

import java.util.List;

/**
 * 문장에서 뽑은 조건 (E1). criteria 는 E2 요청과 같은 모양이고 confirmed 는 늘 false 다.
 * 화면이 확인·수정한 뒤 같은 runId 로 E2 를 부른다. fieldSources 는 "이 말을 이렇게 이해했어요" 표시에 쓴다.
 */
public record CriteriaExtractResponse(int runId, MatchRunRequest.Criteria criteria, List<FieldSource> fieldSources,
        List<String> questions) {
    public record FieldSource(String field, String text) {
    }
}
