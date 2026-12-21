package com.ssafy.mapmates.dto.passport;

import java.util.List;

/**
 * 여행 지도 (F4). countries 는 나라 코드, krSidos 는 국내 시도 코드다.
 * regions 의 code 는 나라면 나라 코드("JP"), 국내 시도면 "KR-11" 꼴이다.
 */
public record AtlasResponse(List<String> countries, List<String> krSidos, double worldRate, double krRate, List<Region> regions) {
    public record Region(String code, List<Integer> applicationIds) {
    }
}
