package com.ssafy.mapmates.dto.passport;

import java.time.LocalDateTime;

import lombok.Data;

/** 완료한 동행 한 건과 그 여행지. 내부용. 여행지를 정하지 않은 일정이면 cityName, countryCode 가 null 이다. */
@Data
public class StampRow {
    private int applicationId;
    private Integer cityId;
    private Integer areaCode;
    private String cityName;
    private String countryCode;
    private LocalDateTime startAtUtc;
    private String timeZone;
    private LocalDateTime completedAtUtc;
}
