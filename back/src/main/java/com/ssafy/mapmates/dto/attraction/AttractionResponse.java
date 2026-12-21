package com.ssafy.mapmates.dto.attraction;

import java.math.BigDecimal;

/** 장소 검색 결과 한 줄 (B7). imageUrl 은 Tour API 사진이고 없으면 null 이다 (D38). */
public record AttractionResponse(
        int attractionNo,
        String title,
        String imageUrl,
        String address,
        BigDecimal lat,
        BigDecimal lng,
        String countryCode,
        Integer cityId,
        Integer areaCode,
        Integer siGunGuCode,
        Integer contentTypeId) {
}
