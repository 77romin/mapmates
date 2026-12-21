package com.ssafy.mapmates.dto.passport;

import java.math.BigDecimal;
import java.util.List;

/** 여행 여권 (F2). adjustedScore 는 공개된 평가가 없으면 null 이다. 스탬프는 완료한 동행마다 하나다. */
public record PassportResponse(String grade, BigDecimal adjustedScore, int reviewCount, int totalMileage, Stats stats,
        List<Stamp> stamps) {
    public record Stats(int completedCount, int cityCount, int countryCount) {
    }

    /** date 는 함께한 첫 일정의 현지 날짜다. */
    public record Stamp(int applicationId, String cityName, String countryCode, String date) {
    }
}
