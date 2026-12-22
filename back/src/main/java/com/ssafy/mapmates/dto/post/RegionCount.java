package com.ssafy.mapmates.dto.post;

import lombok.Data;

/**
 * 지역별 모집 수 한 줄 (C13). 해외는 cityId, 국내는 시·도 areaCode 로 묶는다. 둘 중 하나만 값이 있다.
 */
@Data
public class RegionCount {
    private String name;
    private String countryCode;
    private Integer cityId;
    private Integer areaCode;
    private int openCount;
}
