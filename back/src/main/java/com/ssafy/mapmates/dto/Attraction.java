package com.ssafy.mapmates.dto;

import lombok.Data;

@Data
public class Attraction {
    private Integer no;
    private Integer contentId;
    private String title;
    private Integer contentTypeId;
    private String contentTypeName;
    private Integer areaCode;
    private Integer siGunGuCode;
    private String sidoName;
    private String gugunName;
    private String firstImage1;
    private Double latitude;
    private Double longitude;
    private String tel;
    private String addr1;
    private String addr2;
    private String homepage;
    private String overview;
    /** 국가 코드(ISO, 국내는 KR)와 해외 도시. 국내 관광지는 cityId 가 없다 */
    private String countryCode;
    private String countryName;
    private Integer cityId;
    private String cityName;
    /** 해외 도시의 시간대 (IANA, 예: Asia/Tokyo) */
    private String timeZone;
    /** 데이터 출처: TOURAPI(한국관광공사) / OPENTRIPMAP */
    private String source;
    private String externalId;
    /** 원어(영문) 이름. 해외 관광지에서 한국어 이름을 찾으면 title 은 한국어, 이 값은 원래 이름이다 */
    private String titleEn;
    /** 사진 출처 표기 (위키미디어 공용 사진의 작성자·라이선스) */
    private String imageCredit;
    /** 기준점으로부터의 거리(km) - 주변 검색 시에만 채워진다 */
    private Double distance;
}
