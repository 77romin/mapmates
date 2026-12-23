package com.ssafy.mapmates.dto.match;

import java.time.LocalDateTime;

import lombok.Data;

/** 후보 모집글의 공개 일정 한 줄. 내부용. */
@Data
public class CandidateItemRow {
    private int planItemId;
    private int planId;
    private int postId;
    private String placeName;
    private String imageUrl;
    private String countryCode;
    private Integer cityId;
    private Integer areaCode;
    private Integer siGunGuCode;
    private LocalDateTime startAtUtc;
    private LocalDateTime endAtUtc;
    private String timeZone;
    private int cost;
    private boolean costKnown;
    private String currency;
    private boolean open;
    private int maxMates;
}
