package com.ssafy.mapmates.dto.match;

import lombok.Data;

/** 지역 찾기·제목 찾기 결과 한 줄. 내부용. */
@Data
public class PlaceRow {
    private Integer id;
    private String countryCode;
    private Integer cityId;
    private Integer areaCode;
    private Integer siGunGuCode;
    private String name;
    private String timeZone;
}
