package com.ssafy.mapmates.dto.review;

import lombok.Data;

/** 한 회원이 받은 평가 가운데 공개되고 숨겨지지 않은 것의 건수와 점수 합. 내부용. */
@Data
public class ReviewTotals {
    private int count;
    private long sum;
}
