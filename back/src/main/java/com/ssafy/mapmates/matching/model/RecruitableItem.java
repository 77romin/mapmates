package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.time.ZoneId;

/** 모집글에 공개된 일정 항목 하나. 비용은 1인당 예상 활동 비용(원)이다. */
public record RecruitableItem(
        int postId,
        int planItemId,
        int planId,
        String placeName,
        Destination location,
        Instant start,
        Instant end,
        ZoneId timeZone,
        Integer costKrw,
        boolean costKnown,
        boolean publicItem,
        boolean open) {
}
