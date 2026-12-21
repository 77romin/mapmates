package com.ssafy.mapmates.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.ssafy.mapmates.dto.route.RouteRequest;
import com.ssafy.mapmates.dto.route.RouteRequest.Point;
import com.ssafy.mapmates.dto.route.RouteResponse;
import com.ssafy.mapmates.dto.route.RouteResponse.Segment;

/**
 * 장소 사이 경로 (B6). 외부 길찾기 API 없이 두 점 사이 직선 거리(하버사인 공식)를 준다.
 * 길찾기 API 를 붙이면 이 서비스 안에서만 바꾸고, 실패하면 지금 계산으로 대신한다.
 */
@Service
public class RouteService {
    private static final double EARTH_RADIUS_M = 6_371_000;

    public RouteResponse route(RouteRequest req) {
        List<Point> points = req.points();
        List<Segment> segments = new ArrayList<>();
        int total = 0;
        for (int i = 1; i < points.size(); i++) {
            int d = (int) Math.round(distanceM(points.get(i - 1), points.get(i)));
            segments.add(new Segment(i - 1, i, d));
            total += d;
        }
        return new RouteResponse(true, total, segments);
    }

    static double distanceM(Point a, Point b) {
        double lat1 = Math.toRadians(a.lat().doubleValue());
        double lat2 = Math.toRadians(b.lat().doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(b.lng().doubleValue() - a.lng().doubleValue());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
    }
}
