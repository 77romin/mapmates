package com.ssafy.mapmates.dto.match;

import lombok.Data;

/** 이유 설명에 쓰는 추천 결과 한 줄 (match_results). evidence 는 MatchingEvidence JSON 이다. */
@Data
public class ExplainResultRow {
    private int id;
    private int postId;
    private int rankNo;
    private String evidence;
}
