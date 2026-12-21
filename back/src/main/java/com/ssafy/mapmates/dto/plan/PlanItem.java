package com.ssafy.mapmates.dto.plan;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

/** plan_items 테이블 한 줄. 조회할 때는 장소 이름·사진·좌표와 잠김 여부도 함께 채운다. 내부용. */
@Data
public class PlanItem {
    private Integer id;
    private int planId;
    private int dayNo;
    private int seq;
    private int attractionNo;
    private String memo;
    private int cost;
    private boolean costKnown;
    private LocalDateTime startAtUtc;
    private LocalDateTime endAtUtc;
    private String timeZone;
    private String activityType;
    /** is_public 컬럼. Lombok 이 isPublic 이름을 setPublic 으로 바꾸므로 이름을 바꿔 둔다. */
    private boolean publicItem;
    /** is_open 컬럼. */
    private boolean open;

    // 조회 전용
    private String placeName;
    private String imageUrl;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private boolean locked;
}
