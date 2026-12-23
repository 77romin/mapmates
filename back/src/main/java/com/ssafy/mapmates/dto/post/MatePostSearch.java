package com.ssafy.mapmates.dto.post;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 모집글 목록 조건 (C1). 비어 있는 값은 걸지 않는다.
 * keyword 는 제목·본문·도시·공개 일정의 장소 이름에서 찾는다. 띄어쓰기는 무시한다.
 * startDate, endDate 는 여행지 현지 날짜이고 양 끝을 포함한다. viewerId 는 차단 관계를 빼려고 서버가 채운다.
 */
public record MatePostSearch(
        String countryCode,
        Integer cityId,
        Integer areaCode,
        Integer siGunGuCode,
        LocalDate startDate,
        LocalDate endDate,
        boolean partialAvailable,
        String gender,
        boolean excludeClosingSoon,
        String purpose,
        Integer maxBudgetKrw,
        String category,
        String status,
        String sort,
        BigDecimal swLat,
        BigDecimal swLng,
        BigDecimal neLat,
        BigDecimal neLng,
        String keyword,
        Integer viewerId) {
}
