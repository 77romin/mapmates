package com.ssafy.mapmates.dto.attraction;

import java.math.BigDecimal;

import lombok.Data;

/** attractions 조회 결과. 내부용. */
@Data
public class AttractionRow {
    private int no;
    private String title;
    private String firstImage1;
    private String addr1;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String countryCode;
    private Integer cityId;
    private Integer areaCode;
    private Integer siGunGuCode;
    private Integer contentTypeId;
}
