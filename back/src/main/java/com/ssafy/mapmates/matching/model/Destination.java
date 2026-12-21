package com.ssafy.mapmates.matching.model;

/**
 * 지역. 해외는 국가와 도시 ID, 국내는 KR 과 시도·구군 코드로 나타낸다.
 * 도시 이름 문자열이 아니라 DB 의 지역 ID 로 비교한다.
 */
public record Destination(String countryCode, Integer cityId, Integer areaCode, Integer siGunGuCode) {
    public Destination {
        if (countryCode == null || countryCode.isBlank()) throw new IllegalArgumentException("countryCode is required");
        // 구군 코드는 시도마다 다시 1부터 매겨지므로 시도 없이 쓸 수 없다
        if (siGunGuCode != null && areaCode == null) throw new IllegalArgumentException("siGunGuCode needs areaCode");
    }

    /** 검색 조건(this)이 장소(place)를 포함하는가. 조건에서 비워 둔 단계는 제한하지 않는다. */
    public boolean covers(Destination place) {
        if (place == null || !countryCode.equals(place.countryCode)) return false;
        if (cityId != null && !cityId.equals(place.cityId)) return false;
        if (areaCode != null && !areaCode.equals(place.areaCode)) return false;
        return siGunGuCode == null || siGunGuCode.equals(place.siGunGuCode);
    }
}
