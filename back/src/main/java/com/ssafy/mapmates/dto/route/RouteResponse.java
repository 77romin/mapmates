package com.ssafy.mapmates.dto.route;

import java.util.List;

/**
 * 장소 사이 경로 (B6). 실제 길찾기 대신 직선 거리라 approximate 가 true 다.
 * 화면은 이 값을 보고 점선으로 그려, 직선을 실제 길처럼 보이지 않게 한다.
 */
public record RouteResponse(boolean approximate, int totalDistanceM, List<Segment> segments) {

    /** fromIndex 번째 좌표에서 toIndex 번째 좌표까지. */
    public record Segment(int fromIndex, int toIndex, int distanceM) {
    }
}
