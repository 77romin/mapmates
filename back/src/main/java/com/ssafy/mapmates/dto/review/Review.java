package com.ssafy.mapmates.dto.review;

import lombok.Data;

/** reviews 한 행. 저장할 때 쓴다. */
@Data
public class Review {
    private Integer id;
    private int applicationId;
    private int reviewerId;
    private int revieweeId;
    private int promiseScore;
    private int mannerScore;
    private int commScore;
    private int engagementScore;
    private int againScore;
    private int score;
    private String comment;
}
