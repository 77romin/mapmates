package com.ssafy.mapmates.dto.post;

import lombok.Data;

/** 내가 이 모집글에 보낸 가장 최근 요청과 고른 일정 하나. 내부용. */
@Data
public class MyApplicationRow {
    private int applicationId;
    private String status;
    private Integer planItemId;
}
