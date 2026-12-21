package com.ssafy.mapmates.dto.match;

import lombok.Data;

/** match_results 에 넣을 값. 내부용. */
@Data
public class MatchResultRow {
    private Integer id;
    private int runId;
    private int postId;
    private int rankNo;
    private Double scoreAb;
    private Double scoreBa;
    private Double scoreFinal;
    private String matchedPlanItemIds;
    private String evidence;
}
