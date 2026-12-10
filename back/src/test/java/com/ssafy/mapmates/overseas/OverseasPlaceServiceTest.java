package com.ssafy.mapmates.overseas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.Attraction;

/** OpenTripMap 응답을 관광지로 바꾸는 규칙 */
class OverseasPlaceServiceTest {
    private final OverseasCity paris = new OverseasCity(11, "FR", "파리", "Paris", 48.8566, 2.3522, 8);

    @Test
    void 목록_항목을_관광지로_바꾼다() {
        Attraction a = OverseasPlaceService.toAttraction(paris, Map.of("xid", "W5013364", "name", "Eiffel Tower",
                "kinds", "architecture,towers,interesting_places", "point", Map.of("lon", 2.2945, "lat", 48.8582)));

        assertEquals("Eiffel Tower", a.getTitle());
        assertEquals("Eiffel Tower", a.getTitleEn());
        assertEquals(12, a.getContentTypeId());
        assertEquals("FR", a.getCountryCode());
        assertEquals(11, a.getCityId());
        assertEquals("W5013364", a.getExternalId());
        assertEquals(OverseasPlaceService.SOURCE, a.getSource());
        assertEquals(48.8582, a.getLatitude());
        assertEquals("파리, Paris", a.getAddr1());
    }

    @Test
    void 이름이_없는_장소는_뺀다() {
        assertNull(OverseasPlaceService.toAttraction(paris, Map.of("xid", "N1", "name", "", "point", Map.of("lon", 2.0, "lat", 48.0))));
    }

    @Test
    void 분류를_콘텐츠_타입으로_맞춘다() {
        assertEquals(39, OverseasPlaceService.contentType("foods,restaurants"));
        assertEquals(14, OverseasPlaceService.contentType("cultural,museums,interesting_places"));
        assertEquals(32, OverseasPlaceService.contentType("accomodations,hotels"));
        assertEquals(12, OverseasPlaceService.contentType("natural,beaches"));
    }

    @Test
    void 주소를_한_줄로_만든다() {
        assertEquals("Avenue Anatole France 5, Paris, France", OverseasPlaceService.address(
                Map.of("road", "Avenue Anatole France", "house_number", "5", "city", "Paris", "country", "France")));
        assertNull(OverseasPlaceService.address(null));
    }
}
