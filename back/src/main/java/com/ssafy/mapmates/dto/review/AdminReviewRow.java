package com.ssafy.mapmates.dto.review;

import java.time.LocalDateTime;

import lombok.Data;

/** 관리자 평가 목록의 한 줄. 내부용. */
@Data
public class AdminReviewRow {
    private int reviewId;
    private int applicationId;
    private int reviewerId;
    private String reviewerNickname;
    private int revieweeId;
    private String revieweeNickname;
    private int promiseScore;
    private int mannerScore;
    private int commScore;
    private int engagementScore;
    private int againScore;
    private int score;
    private String comment;
    private String status;
    private LocalDateTime publishedAtUtc;
    private LocalDateTime createdAtUtc;
    private int reportCount;
}
