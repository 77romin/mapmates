package com.ssafy.mapmates.dto.match;

import lombok.Data;

/** match_runs 한 줄. 내부용. */
@Data
public class MatchRun {
    private Integer id;
    private int memberId;
    private String queryText;
    private String criteria;
    private String algorithmCode;
    private String algorithmVersion;
    private String policyVersion;
    private Integer candidateCount;
    private Integer eligibleCount;
    private Integer resultCount;
}
