package com.ssafy.mapmates.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.algorithm.SunCalculator;
import com.ssafy.mapmates.dao.OverseasDao;
import com.ssafy.mapmates.dto.Attraction;
import com.ssafy.mapmates.service.AttractionService;
import com.ssafy.mapmates.service.InfoService;

import lombok.RequiredArgsConstructor;

/** 관광지 조회(F101~F103) + 부가정보(날씨·일출일몰·충전소·주변 축제/상권) */
@RestController
@RequestMapping("/api/attractions")
@RequiredArgsConstructor
public class AttractionController {
    private final AttractionService attractionService;
    private final InfoService infoService;
    private final OverseasDao overseasDao;

    @GetMapping("/sidos")
    public List<Map<String, Object>> sidos() { return attractionService.sidos(); }

    @GetMapping("/guguns")
    public List<Map<String, Object>> guguns(@RequestParam int sidoCode) { return attractionService.guguns(sidoCode); }

    /** 해외 국가 목록 (국가별 관광지 수 포함) */
    @GetMapping("/countries")
    public List<Map<String, Object>> countries() { return overseasDao.countries(); }

    /** 해외 도시 목록. countryCode 가 없으면 모든 도시 */
    @GetMapping("/cities")
    public List<Map<String, Object>> cities(@RequestParam(required = false) String countryCode) {
        return overseasDao.cities(countryCode == null || countryCode.isBlank() ? null : countryCode.toUpperCase());
    }

    @GetMapping("/content-types")
    public List<Map<String, Object>> contentTypes() { return attractionService.contentTypes(); }

    @GetMapping
    public Map<String, Object> search(@RequestParam(required = false) Integer sidoCode,
            @RequestParam(required = false) Integer gugunCode, @RequestParam(required = false) Integer contentTypeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Double minLat, @RequestParam(required = false) Double maxLat,
            @RequestParam(required = false) Double minLng, @RequestParam(required = false) Double maxLng,
            @RequestParam(defaultValue = "KR") String countryCode, @RequestParam(required = false) Integer cityId,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "30") int size) {
        // 네 값이 모두 있으면 지도에 보이는 영역 안에서 검색한다
        double[] box = minLat != null && maxLat != null && minLng != null && maxLng != null
                ? new double[] { minLat, maxLat, minLng, maxLng } : null;
        return attractionService.search(sidoCode, gugunCode, contentTypeId, keyword, box, countryCode, cityId, page, size);
    }

    @GetMapping("/{no}")
    public Attraction detail(@PathVariable int no) { return attractionService.getDetail(no); }

    /** 주변 장소. kind: festival(축제·행사 15), store(쇼핑 38·음식점 39), stay(숙박 32), sight(관광지 12·문화시설 14), all */
    @GetMapping("/{no}/nearby")
    public List<Attraction> nearby(@PathVariable int no, @RequestParam(defaultValue = "all") String kind,
            @RequestParam(defaultValue = "5") double radius) {
        Attraction a = attractionService.get(no);
        List<Integer> types = switch (kind) {
            case "festival" -> List.of(15);
            case "store" -> List.of(38, 39);
            case "stay" -> List.of(32);
            case "sight" -> List.of(12, 14);
            default -> null;
        };
        return attractionService.nearby(a.getLatitude(), a.getLongitude(), radius, types, 20);
    }

    @GetMapping("/{no}/weather")
    public Map<String, Object> weather(@PathVariable int no) {
        Attraction a = attractionService.get(no);
        // 기상청 단기예보는 국내 격자만 다루므로 해외는 Open-Meteo 로 조회한다
        if (AttractionService.isOverseas(a)) return infoService.weatherGlobal(a.getLatitude(), a.getLongitude());
        return infoService.weather(a.getLatitude(), a.getLongitude());
    }

    @GetMapping("/{no}/sun")
    public SunCalculator.SunTimes sun(@PathVariable int no) {
        Attraction a = attractionService.get(no);
        if (a.getTimeZone() != null) { // 해외는 현지 시각으로 보여 준다
            java.time.ZoneId zone = java.time.ZoneId.of(a.getTimeZone());
            java.time.LocalDate today = java.time.LocalDate.now(zone);
            int offset = zone.getRules().getOffset(today.atStartOfDay(zone).toInstant()).getTotalSeconds() / 60;
            return SunCalculator.calc(a.getLatitude(), a.getLongitude(), today, offset);
        }
        return infoService.sun(a.getLatitude(), a.getLongitude(), null);
    }

    @GetMapping("/{no}/chargers")
    public Map<String, Object> chargers(@PathVariable int no, @RequestParam(defaultValue = "3") double radius) {
        Attraction a = attractionService.get(no);
        if (AttractionService.isOverseas(a)) return Map.of("available", false, "message", "해외 충전소 정보는 아직 제공하지 않습니다.");
        return infoService.chargers(a.getLatitude(), a.getLongitude(), a.getAreaCode(), radius);
    }
}
