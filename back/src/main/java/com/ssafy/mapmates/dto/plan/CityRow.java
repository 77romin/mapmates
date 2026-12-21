package com.ssafy.mapmates.dto.plan;

import lombok.Data;

/** 일정 저장 때 쓰는 해외 도시 정보. 시간대와 나라는 도시에서 정한다. */
@Data
public class CityRow {
    private int cityId;
    private String countryCode;
    private String timeZone;
}
