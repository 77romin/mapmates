package com.ssafy.mapmates.dto.application;

import java.time.LocalDateTime;

import lombok.Data;

/** 요청을 보낼 모집글의 상태와 공개 일정 하나. 내부용. */
@Data
public class ApplyTarget {
    private int postId;
    private int hostId;
    private String postStatus;
    private LocalDateTime deadlineAtUtc;
    private String preferredGender;
    private Integer maxBudgetKrw;
    private String hostAccountStatus;
    private Integer planItemId;
    private boolean itemOpen;
    private LocalDateTime startAtUtc;
}
