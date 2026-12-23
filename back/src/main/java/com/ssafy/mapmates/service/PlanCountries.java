package com.ssafy.mapmates.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;

/** ISO 국가와 IANA 시간대. zone.tab의 좌표는 시간대의 대표 지점이며 실제 방문 장소가 아니다. */
@Component
public class PlanCountries {
    public record Zone(String id, double lat, double lng) {}
    public record Country(String code, String label, String english, String currency, List<Zone> zones) {}
    private final Map<String, Country> countries = new HashMap<>();

    public PlanCountries() throws IOException {
        Map<String, List<Zone>> zones = new HashMap<>();
        var supported = ZoneId.getAvailableZoneIds();
        // https://data.iana.org/time-zones/tzdb/zone.tab (public domain)
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("zone.tab").getInputStream(), StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\t");
                String id = fields[2];
                if (!supported.contains(id)) continue;
                String[] coords = fields[1].split("(?=[+-])");
                zones.computeIfAbsent(fields[0], k -> new ArrayList<>())
                        .add(new Zone(id, degrees(coords[0], 2), degrees(coords[1], 3)));
            }
        }
        for (String code : Locale.getISOCountries()) {
            Locale locale = Locale.of("", code);
            Currency currency = Currency.getInstance(locale);
            countries.put(code, new Country(code, locale.getDisplayCountry(Locale.KOREAN),
                    locale.getDisplayCountry(Locale.ENGLISH), currency == null ? "KRW" : currency.getCurrencyCode(),
                    zones.getOrDefault(code, List.of(new Zone("UTC", 0, 0)))));
        }
    }

    private static double degrees(String value, int digits) {
        int i = digits + 1;
        double result = Integer.parseInt(value.substring(1, i)) + Integer.parseInt(value.substring(i, i + 2)) / 60.0;
        if (value.length() > i + 2) result += Integer.parseInt(value.substring(i + 2)) / 3600.0;
        return value.startsWith("-") ? -result : result;
    }

    public List<Country> overseas() {
        return countries.values().stream().filter(c -> !"KR".equals(c.code())).toList();
    }

    public Country require(String code, String zone) {
        Country country = countries.get(code);
        if (country == null || "KR".equals(code) || country.zones().stream().noneMatch(z -> z.id().equals(zone))) {
            throw new ApiException(ErrorCode.PLAN_REGION_INVALID);
        }
        return country;
    }
}
