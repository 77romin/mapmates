package com.ssafy.mapmates.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** 해외 날씨(Open-Meteo) 응답을 화면 형식으로 바꾸는지 */
class InfoServiceWeatherTest {
    @Test
    void 지금부터_3시간_간격으로_고른다() {
        List<String> times = new ArrayList<>();
        List<Object> temps = new ArrayList<>(), pops = new ArrayList<>(), codes = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            times.add(String.format("2026-12-10T%02d:00", h));
            temps.add(10.4 + h);
            pops.add(h);
            codes.add(h < 12 ? 0 : 61);
        }
        Map<String, Object> body = Map.of("hourly", Map.of("time", times, "temperature_2m", temps,
                "precipitation_probability", pops, "weather_code", codes));

        List<Map<String, Object>> f = InfoService.openMeteoForecasts(body, LocalDateTime.of(2026, 12, 10, 9, 20));

        assertEquals(5, f.size()); // 09, 12, 15, 18, 21시
        assertEquals("20261210 0900", f.get(0).get("time"));
        assertEquals(19L, f.get(0).get("TMP"));
        assertEquals("맑음", f.get(0).get("summary"));
        assertEquals("비", f.get(1).get("summary"));
    }
}
