package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/** 장소 검색(B7)과 장소 사이 경로(B6). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AttractionRouteApiTest {
    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    record Res(int status, Map<String, Object> body) {
    }

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, String token, Object body) {
        RestClient client = RestClient.create("http://localhost:" + port);
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (token != null) spec.header("Authorization", "Bearer " + token);
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    String token() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true));
        call(HttpMethod.POST, "/api/auth/join", null,
                Map.of("email", id + "@example.com", "password", "Trip2026!", "nickname", "r" + id, "agreements", agreements));
        return (String) call(HttpMethod.POST, "/api/auth/login", null,
                Map.of("email", id + "@example.com", "password", "Trip2026!")).body().get("token");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 검색어로_장소를_찾고_사진이_있는_장소를_먼저_준다() {
        String word = "검색" + UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO attractions (title) VALUES (?)", word + " 사진없음");
        jdbc.update("INSERT INTO attractions (title, first_image1) VALUES (?, 'https://example.com/a.jpg')", word + " 사진있음");

        Res res = call(HttpMethod.GET, "/api/attractions?keyword=" + word, null, null);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("total", 2);
        List<Map<String, Object>> items = (List<Map<String, Object>>) res.body().get("items");
        assertThat(items.get(0)).containsEntry("imageUrl", "https://example.com/a.jpg");
        assertThat(items.get(1)).containsEntry("imageUrl", null);
    }

    @Test
    void 검색어도_지역도_없으면_400() {
        assertThat(call(HttpMethod.GET, "/api/attractions", null, null).status()).isEqualTo(400);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 경로는_구간별_직선_거리를_어림값으로_준다() {
        // 서울시청 → 광화문 (약 0.9km) → 경복궁
        Map<String, Object> body = Map.of("points", List.of(Map.of("lat", 37.5663, "lng", 126.9779),
                Map.of("lat", 37.5759, "lng", 126.9769), Map.of("lat", 37.5796, "lng", 126.9770)));

        Res res = call(HttpMethod.POST, "/api/plans/route", token(), body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("approximate", true);
        List<Map<String, Object>> segments = (List<Map<String, Object>>) res.body().get("segments");
        assertThat(segments).hasSize(2);
        assertThat((Integer) segments.get(0).get("distanceM")).isBetween(1000, 1150);
        assertThat(call(HttpMethod.POST, "/api/plans/route", null, body).status()).isEqualTo(401);
    }
}
