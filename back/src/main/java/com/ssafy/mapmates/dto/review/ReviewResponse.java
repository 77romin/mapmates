package com.ssafy.mapmates.dto.review;

/** published 는 상대도 평가를 마쳐 두 평가가 함께 공개됐다는 뜻이다. */
public record ReviewResponse(int reviewId, int applicationId, int score, boolean published) {
}
