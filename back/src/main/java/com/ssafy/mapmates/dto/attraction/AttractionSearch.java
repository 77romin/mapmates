package com.ssafy.mapmates.dto.attraction;

/** 장소 검색 조건 (B7). 국내는 areaCode(필요하면 siGunGuCode), 해외는 cityId 로 좁힌다 (D43). */
public record AttractionSearch(
        String keyword,
        String countryCode,
        Integer cityId,
        Integer areaCode,
        Integer siGunGuCode,
        Integer contentTypeId) {
}
