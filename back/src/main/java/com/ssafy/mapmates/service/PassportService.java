package com.ssafy.mapmates.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dao.PassportDao;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.passport.AtlasResponse;
import com.ssafy.mapmates.dto.passport.PassportResponse;
import com.ssafy.mapmates.dto.passport.StampRow;

import lombok.RequiredArgsConstructor;

/** 여행 여권 (F2) 과 여행 지도 (F4). 둘 다 완료한 동행에서 만든다. */
@Service
@RequiredArgsConstructor
public class PassportService {
    /** 탐험률의 분모. 세계는 UN 회원국 193 과 참관국 2, 국내는 시도 17 곳이다. */
    static final int WORLD_COUNTRIES = 195;
    static final int KR_SIDOS = 17;
    private static final String KR = "KR";

    private final PassportDao passportDao;
    private final MemberDao memberDao;

    @Transactional(readOnly = true)
    public PassportResponse getPassport(int memberId) {
        Member member = memberDao.findById(memberId);
        if (member == null) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        List<StampRow> rows = passportDao.findStamps(memberId);

        TreeSet<String> cities = new TreeSet<>();
        TreeSet<String> countries = new TreeSet<>();
        List<PassportResponse.Stamp> stamps = new ArrayList<>();
        for (StampRow row : rows) {
            if (row.getCountryCode() != null) {
                countries.add(row.getCountryCode());
                cities.add(row.getCityId() != null ? "C" + row.getCityId() : "S" + row.getAreaCode());
            }
            stamps.add(new PassportResponse.Stamp(row.getApplicationId(), row.getCityName(), row.getCountryCode(), localDate(row)));
        }
        return new PassportResponse(member.getGrade(), member.getReviewCount() == 0 ? null : member.getAdjustedScore(),
                member.getReviewCount(), member.getTotalMileage(),
                new PassportResponse.Stats(rows.size(), cities.size(), countries.size()), stamps);
    }

    @Transactional(readOnly = true)
    public AtlasResponse getAtlas(int memberId) {
        Map<String, List<Integer>> byCountry = new LinkedHashMap<>();
        Map<String, List<Integer>> bySido = new LinkedHashMap<>();
        for (StampRow row : passportDao.findStamps(memberId)) {
            if (row.getCountryCode() == null) continue;
            byCountry.computeIfAbsent(row.getCountryCode(), k -> new ArrayList<>()).add(row.getApplicationId());
            if (KR.equals(row.getCountryCode()) && row.getAreaCode() != null) {
                bySido.computeIfAbsent(String.valueOf(row.getAreaCode()), k -> new ArrayList<>()).add(row.getApplicationId());
            }
        }
        List<AtlasResponse.Region> regions = new ArrayList<>();
        byCountry.forEach((code, ids) -> regions.add(new AtlasResponse.Region(code, ids)));
        bySido.forEach((code, ids) -> regions.add(new AtlasResponse.Region(KR + "-" + code, ids)));
        return new AtlasResponse(byCountry.keySet().stream().sorted().toList(), bySido.keySet().stream().sorted().toList(),
                rate(byCountry.size(), WORLD_COUNTRIES), rate(bySido.size(), KR_SIDOS), regions);
    }

    private static double rate(int visited, int all) {
        return BigDecimal.valueOf(visited).divide(BigDecimal.valueOf(all), 4, RoundingMode.HALF_UP).doubleValue();
    }

    /** 함께한 첫 일정의 현지 날짜. 일정 시각이 없으면 완료한 날로 대신한다. */
    private static String localDate(StampRow row) {
        LocalDateTime utc = row.getStartAtUtc() != null ? row.getStartAtUtc() : row.getCompletedAtUtc();
        if (utc == null) return null;
        ZoneId zone = ZoneId.of(Objects.requireNonNullElse(row.getTimeZone(), MileageService.KST));
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDate().toString();
    }
}
