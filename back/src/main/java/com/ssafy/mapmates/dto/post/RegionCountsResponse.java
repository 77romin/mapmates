package com.ssafy.mapmates.dto.post;

import java.util.List;

/** 지역별 모집 수 (C13). 모집 중인 글이 많은 지역부터 준다. 없으면 빈 목록. */
public record RegionCountsResponse(List<RegionCount> items) {
}
