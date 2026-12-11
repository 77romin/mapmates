package com.ssafy.mapmates.overseas;

import java.util.Map;

/** 해외 도시 (cities 테이블 한 줄) */
public record OverseasCity(int cityId, String countryCode, String nameKo, String nameEn, double latitude, double longitude, int radiusKm) {
    public static OverseasCity from(Map<String, Object> m) {
        return new OverseasCity(((Number) m.get("cityId")).intValue(), (String) m.get("countryCode"), (String) m.get("nameKo"),
                (String) m.get("nameEn"), ((Number) m.get("latitude")).doubleValue(), ((Number) m.get("longitude")).doubleValue(),
                ((Number) m.get("radiusKm")).intValue());
    }
}
