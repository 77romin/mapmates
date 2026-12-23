package com.ssafy.mapmates.dto.post;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

/** 모집글에 보여 줄 공개 일정 한 줄. 내부용. */
@Data
public class PostItemRow {
    private int postId;
    private int planItemId;
    private int dayNo;
    private int seq;
    private LocalDateTime startAtUtc;
    private LocalDateTime endAtUtc;
    private int cost;
    private boolean costKnown;
    private boolean open;
    private int maxMates;
    private int mateCount; // 확정·완료한 동행 수
    private String placeName;
    private String imageUrl;
    private BigDecimal latitude;
    private BigDecimal longitude;
}
