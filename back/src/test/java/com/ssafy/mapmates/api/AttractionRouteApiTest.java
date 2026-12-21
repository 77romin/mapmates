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

    /** 테스트가 넣은 장소. 끝나면 지운다. */
    final List<Integer> inserted = new java.util.ArrayList<>();

    void place(String title, String image, Integer areaCode, Double lat, Double lng) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO attractions (title, first_image1, area_code, latitude, longitude) VALUES (?, ?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            ps.setObject(2, image);
            ps.setObject(3, areaCode);
            ps.setObject(4, lat);
            ps.setObject(5, lng);
            return ps;
        }, keys);
        inserted.add(keys.getKey().intValue());
    }

    @org.junit.jupiter.api.AfterEach
    void cleanUp() {
        inserted.forEach(no -> jdbc.update("DELETE FROM attractions WHERE no = ?", no));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 검색어로_장소를_찾고_사진이_있는_장소를_먼저_준다() {
        String word = "검색" + UUID.randomUUID().toString().substring(0, 6);
        place(word + " 사진없음", null, null, 37.5, 127.0);
        place(word + " 사진있음", "https://example.com/a.jpg", null, 37.5, 127.0);

        Res res = call(HttpMethod.GET, "/api/attractions?keyword=" + word, null, null);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("total", 2);
        List<Map<String, Object>> items = (List<Map<String, Object>>) res.body().get("items");
        assertThat(items.get(0)).containsEntry("imageUrl", "https://example.com/a.jpg");
        assertThat(items.get(1)).containsEntry("imageUrl", null);
    }

    @Test
    void 검색어도_지역도_없거나_시군구만_보내면_400() {
        assertThat(call(HttpMethod.GET, "/api/attractions", null, null).status()).isEqualTo(400);
        assertThat(call(HttpMethod.GET, "/api/attractions?countryCode=KR", null, null).status()).isEqualTo(400);
        assertThat(call(HttpMethod.GET, "/api/attractions?keyword=궁&siGunGuCode=1", null, null).status()).isEqualTo(400);
    }

    @Test
    void 좌표가_없는_장소는_검색에서_빠진다() {
        String word = "좌표" + UUID.randomUUID().toString().substring(0, 6);
        place(word + " 있음", null, null, 37.5, 127.0);
        place(word + " 없음", null, null, null, null);

        assertThat(call(HttpMethod.GET, "/api/attractions?keyword=" + word, null, null).body()).containsEntry("total", 1);
    }

    @Test
    void 검색어의_퍼센트와_밑줄은_글자_그대로_찾는다() {
        String word = "기호" + UUID.randomUUID().toString().substring(0, 6);
        place(word + " 100%_할인", null, null, 37.5, 127.0);
        place(word + " 1000원", null, null, 37.5, 127.0);

        assertThat(call(HttpMethod.GET, "/api/attractions?keyword=" + word + " 100%_", null, null).body())
                .containsEntry("total", 1);
        // % 한 글자만 보내도 전체가 걸리지 않는다
        assertThat((Integer) call(HttpMethod.GET, "/api/attractions?keyword=%", null, null).body().get("total"))
                .isLessThan(jdbc.queryForObject("SELECT COUNT(*) FROM attractions", Integer.class));
    }

    @Test
    void 시도와_시군구로_좁힌다() {
        jdbc.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (1, '서울')");
        String word = "지역" + UUID.randomUUID().toString().substring(0, 6);
        place(word + " 서울", null, 1, 37.5, 127.0);
        place(word + " 어딘가", null, null, 37.5, 127.0);

        assertThat(call(HttpMethod.GET, "/api/attractions?keyword=" + word + "&areaCode=1", null, null).body())
                .containsEntry("total", 1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 경로는_구간별_직선_거리를_어림값으로_준다() {
        // 서울시청 → 광화문 (약 1.07km) → 경복궁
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
