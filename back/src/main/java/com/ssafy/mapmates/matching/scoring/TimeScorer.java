package com.ssafy.mapmates.matching.scoring;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.TreeMap;

import com.ssafy.mapmates.matching.model.Factor;
import com.ssafy.mapmates.matching.model.FactorScore;
import com.ssafy.mapmates.matching.model.ReasonCode;
import com.ssafy.mapmates.matching.model.RecruitableItem;

/**
 * 시간 선호: 함께할 일정의 그날 첫 시작 시각이 선호 시작 시각과 얼마나 가까운가.
 * max(0, 1 - 차이(분) / 720). 여러 날이면 날마다 계산해 평균한다. 시각은 여행지 현지 시각으로 본다.
 */
public final class TimeScorer implements CriterionScorer {
    /** 평균 차이가 이 분 이하면 맞는다고 설명한다. */
    private static final long MATCH_MAX_MINUTES = 60;

    @Override
    public Factor factor() {
        return Factor.START_TIME;
    }

    @Override
    public FactorScore score(ScoringInput input) {
        double weight = input.policy().weight(Factor.START_TIME);
        LocalTime preferred = input.evaluatorPreferences().preferredStartTime();
        if (preferred == null) return FactorScore.unknown(Factor.START_TIME, input.direction(), weight, ReasonCode.START_TIME_UNKNOWN, "PREFERENCE");

        // 현지 날짜별 첫 시작 시각
        Map<LocalDate, LocalTime> firstStartByDate = new TreeMap<>();
        for (RecruitableItem item : input.sharedSchedule().matchedItems()) {
            ZoneId zone = item.timeZone();
            if (zone == null) continue;
            ZonedDateTime local = item.start().atZone(zone);
            firstStartByDate.merge(local.toLocalDate(), local.toLocalTime(), (a, b) -> a.isBefore(b) ? a : b);
        }
        if (firstStartByDate.isEmpty()) return FactorScore.unknown(Factor.START_TIME, input.direction(), weight, ReasonCode.START_TIME_UNKNOWN, "SCHEDULE");

        int normalization = input.policy().timeNormalizationMinutes();
        int preferredMinutes = preferred.toSecondOfDay() / 60;
        double scoreSum = 0;
        long differenceSum = 0;
        for (LocalTime actual : firstStartByDate.values()) {
            long difference = Math.abs(actual.toSecondOfDay() / 60 - preferredMinutes);
            differenceSum += difference;
            scoreSum += Math.max(0.0, 1.0 - (double) difference / normalization);
        }
        int days = firstStartByDate.size();
        long averageDifference = Math.round((double) differenceSum / days);
        ReasonCode code = averageDifference <= MATCH_MAX_MINUTES ? ReasonCode.START_TIME_MATCH : ReasonCode.START_TIME_DIFF;
        LocalTime firstDayStart = firstStartByDate.values().iterator().next();
        return new FactorScore(Factor.START_TIME, input.direction(), scoreSum / days, weight, code,
                Map.of("actualStartTime", firstDayStart.toString(), "differenceMinutes", averageDifference));
    }
}
