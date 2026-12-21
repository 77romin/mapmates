package com.ssafy.mapmates.dto.route;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 장소 사이 경로 요청 (B6). 방문 순서대로 좌표를 보낸다. */
public record RouteRequest(
        @NotNull(message = "좌표 목록이 필요해요")
        @Size(min = 2, max = 30, message = "좌표는 2개에서 30개까지 보낼 수 있어요") List<@Valid @NotNull Point> points) {

    public record Point(
            @NotNull(message = "위도가 필요해요") @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
            @NotNull(message = "경도가 필요해요") @DecimalMin("-180") @DecimalMax("180") BigDecimal lng) {
    }
}
