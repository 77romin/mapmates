package com.ssafy.mapmates.dto.review;

/** 관리자 평가 목록의 한 건 (H6). reportCount 는 이 평가가 신고된 횟수다. 시각은 한국 시각이다. */
public record AdminReviewResponse(int reviewId, int applicationId, Writer reviewer, Writer reviewee, int score, Scores scores,
        String comment, String status, boolean published, int reportCount, String createdAt) {
    public record Writer(int memberId, String nickname) {
    }

    public record Scores(int promise, int manner, int communication, int participation, int rejoin) {
    }
}
