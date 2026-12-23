package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/** 실제 서버와 MySQL(mapmates3_test) 로 내 일정 B1~B5 를 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PlanApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    RestClient client;
    int museum;
    int market;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        int planId() {
            return (Integer) body.get("planId");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items() {
            return (List<Map<String, Object>>) body.get("items");
        }
    }

    record User(int id, String token) {
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        jdbc.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (1, '서울')");
        museum = insert("INSERT INTO attractions (title, area_code, first_image1, latitude, longitude) "
                + "VALUES ('국립중앙박물관', 1, 'https://example.com/museum.jpg', 37.5238, 126.9804)");
        market = insert("INSERT INTO attractions (title, area_code) VALUES ('광장시장', 1)");
    }

    // ---- 도우미 ----

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, User user, Object body) {
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (user != null) spec.header("Authorization", "Bearer " + user.token());
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    int insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return keys.getKey().intValue();
    }

    User join() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD, "nickname", "p" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD)).retrieve().body(Map.class);
        return new User((Integer) joined.get("memberId"), (String) login.get("token"));
    }

    static Map<String, Object> item(Integer id, int seq, int attractionNo, String startAt, String endAt) {
        Map<String, Object> it = new HashMap<>();
        if (id != null) it.put("id", id);
        it.put("seq", seq);
        it.put("attractionNo", attractionNo);
        it.put("startAt", startAt);
        it.put("endAt", endAt);
        it.put("cost", 10000);
        it.put("costKnown", true);
        it.put("isPublic", true);
        it.put("activityType", "CULTURE");
        return it;
    }

    /** 서울 12/28~12/29 이틀 일정 본문. */
    Map<String, Object> plan(List<Map<String, Object>> items) {
        Map<String, Object> p = new HashMap<>();
        p.put("title", "서울 박물관 여행");
        p.put("areaCode", 1);
        p.put("startDate", "2026-12-28");
        p.put("endDate", "2026-12-29");
        p.put("description", "천천히 둘러봐요");
        p.put("items", items);
        return p;
    }

    Res createDefault(User user) {
        return call(HttpMethod.POST, "/api/plans", user, plan(List.of(
                item(null, 0, museum, "2026-12-28T10:00:00", "2026-12-28T12:00:00"),
                item(null, 0, market, "2026-12-29T18:00:00", "2026-12-29T20:00:00"))));
    }

    // ---- B3 등록 · B2 상세 ----

    @Test
    void 해외_핀_두_개를_저장하고_재조회해도_시간대와_좌표를_유지한다() {
        User me = join();
        var first = item(null, 0, museum, "2026-12-28T10:00:00", "2026-12-28T11:00:00");
        var second = item(null, 1, museum, "2026-12-28T12:00:00", "2026-12-28T13:00:00");
        first.remove("attractionNo");
        second.remove("attractionNo");
        first.put("pin", Map.of("title", "마드리드 광장", "lat", 40.415, "lng", -3.707));
        second.put("pin", Map.of("title", "프라도 미술관", "lat", 40.413, "lng", -3.692));
        var body = plan(List.of(first, second));
        body.remove("areaCode");
        body.put("countryCode", "ES");
        body.put("currency", "EUR");
        body.put("timeZone", "Asia/Seoul");
        assertThat(call(HttpMethod.POST, "/api/plans", me, body).code()).isEqualTo("PLAN_REGION_INVALID");
        body.put("timeZone", "Europe/Madrid");
        var saved = call(HttpMethod.POST, "/api/plans", me, body);
        assertThat(saved.status()).isEqualTo(200);
        var detail = call(HttpMethod.GET, "/api/plans/" + saved.planId(), me, null);
        assertThat(detail.body()).containsEntry("countryCode", "ES").containsEntry("timeZone", "Europe/Madrid");
        assertThat(detail.items()).hasSize(2);
        assertThat(detail.items().get(0)).containsEntry("placeName", "마드리드 광장").containsEntry("lng", -3.707);
        assertThat(detail.items().get(1)).containsEntry("placeName", "프라도 미술관").containsEntry("startAt", "2026-12-28T12:00:00");
        var lookup = call(HttpMethod.GET, "/api/attractions?countryCode=ES&keyword=마드리드", me, null);
        assertThat(lookup.items()).noneMatch(it -> it.get("attractionNo").equals(detail.items().get(0).get("attractionNo")));
        first.remove("pin");
        first.put("attractionNo", detail.items().get(0).get("attractionNo"));
        assertThat(call(HttpMethod.POST, "/api/plans", join(), body).code()).isEqualTo("PLACE_NOT_FOUND");
        first.put("id", detail.items().get(0).get("planItemId"));
        body.put("version", detail.body().get("version"));
        body.put("items", List.of(first));
        String path = "/api/plans/" + saved.planId();
        var updated = call(HttpMethod.PUT, path, me, body);
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.items()).hasSize(1);
        call(HttpMethod.DELETE, path, me, null);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attractions WHERE no IN (?,?)", Integer.class,
                first.get("attractionNo"), detail.items().get(1).get("attractionNo"))).isZero();
    }

    @Test
    void 일정을_만들면_현지_시각과_날짜별_순서로_돌려준다() {
        User me = join();
        Res res = createDefault(me);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("timeZone", "Asia/Seoul").containsEntry("currency", "KRW")
                .containsEntry("version", 0).containsEntry("description", "천천히 둘러봐요");
        assertThat((String) res.body().get("createdAt")).endsWith("Z");
        assertThat(res.items()).hasSize(2);
        Map<String, Object> first = res.items().get(0);
        assertThat(first).containsEntry("dayNo", 1).containsEntry("placeName", "국립중앙박물관")
                .containsEntry("startAt", "2026-12-28T10:00:00").containsEntry("isOpen", false)
                .containsEntry("locked", false);
        assertThat(res.items().get(1)).containsEntry("dayNo", 2);

        // DB 에는 UTC 로 들어간다 (서울은 9시간 빠르다)
        String utc = jdbc.queryForObject("SELECT DATE_FORMAT(start_at_utc, '%Y-%m-%d %H:%i') FROM plan_items WHERE id = ?",
                String.class, first.get("planItemId"));
        assertThat(utc).isEqualTo("2026-12-28 01:00");

        Res detail = call(HttpMethod.GET, "/api/plans/" + res.planId(), me, null);
        assertThat(detail.status()).isEqualTo(200);
        assertThat(detail.items()).hasSize(2);
    }

    @Test
    void 해외_도시를_고르면_요청과_상관없이_그_도시_시간대로_저장한다() {
        User me = join();
        jdbc.update("INSERT IGNORE INTO countries (country_code, name_ko, name_en) VALUES ('JP', '일본', 'Japan')");
        jdbc.update("INSERT IGNORE INTO cities (country_code, name_ko, name_en, latitude, longitude, time_zone) "
                + "VALUES ('JP', '도쿄', 'Tokyo', 35.68, 139.69, 'Asia/Tokyo')");
        int tokyo = jdbc.queryForObject("SELECT city_id FROM cities WHERE name_en = 'Tokyo'", Integer.class);
        int shrine = insert("INSERT INTO attractions (title, country_code, city_id, latitude, longitude) "
                + "VALUES ('메이지 신궁', 'JP', ?, 35.6764, 139.6993)", tokyo);
        Map<String, Object> body = plan(List.of(item(null, 0, shrine, "2026-12-28T10:00:00", "2026-12-28T11:00:00")));
        body.remove("areaCode");
        body.put("cityId", tokyo);
        body.put("timeZone", "Europe/Paris"); // 보내도 무시하고 도시 시간대를 쓴다
        body.put("currency", "JPY");

        Res res = call(HttpMethod.POST, "/api/plans", me, body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("cityId", tokyo).containsEntry("currency", "JPY")
                .containsEntry("timeZone", "Asia/Tokyo");
        assertThat(res.items().get(0)).containsEntry("startAt", "2026-12-28T10:00:00");
        // 도쿄 10시 = UTC 01시
        assertThat(jdbc.queryForObject("SELECT DATE_FORMAT(start_at_utc, '%H:%i') FROM plan_items WHERE plan_id = ?",
                String.class, res.planId())).isEqualTo("01:00");
    }

    @Test
    void 일정과_다른_나라의_장소는_넣을_수_없다() {
        User me = join();
        jdbc.update("INSERT IGNORE INTO countries (country_code, name_ko, name_en) VALUES ('JP', '일본', 'Japan')");
        jdbc.update("INSERT IGNORE INTO cities (country_code, name_ko, name_en, latitude, longitude, time_zone) "
                + "VALUES ('JP', '도쿄', 'Tokyo', 35.68, 139.69, 'Asia/Tokyo')");
        int tokyo = jdbc.queryForObject("SELECT city_id FROM cities WHERE name_en = 'Tokyo'", Integer.class);
        Map<String, Object> body = plan(List.of(item(null, 0, museum, "2026-12-28T10:00:00", "2026-12-28T11:00:00")));
        body.remove("areaCode");
        body.put("cityId", tokyo);

        assertThat(call(HttpMethod.POST, "/api/plans", me, body).code()).isEqualTo("PLAN_PLACE_REGION_MISMATCH");
    }

    @Test
    void 일정_등록_규칙을_어기면_400() {
        User me = join();

        Map<String, Object> bothRegion = plan(List.of());
        bothRegion.put("cityId", 1);
        assertThat(call(HttpMethod.POST, "/api/plans", me, bothRegion).code()).isEqualTo("PLAN_REGION_INVALID");

        Map<String, Object> reversed = plan(List.of());
        reversed.put("endDate", "2026-12-27");
        assertThat(call(HttpMethod.POST, "/api/plans", me, reversed).code()).isEqualTo("PLAN_PERIOD_INVALID");

        Res backward = call(HttpMethod.POST, "/api/plans", me,
                plan(List.of(item(null, 0, museum, "2026-12-28T12:00:00", "2026-12-28T10:00:00"))));
        assertThat(backward.code()).isEqualTo("PLAN_ITEM_TIME_INVALID");

        Res outside = call(HttpMethod.POST, "/api/plans", me,
                plan(List.of(item(null, 0, museum, "2026-12-30T10:00:00", "2026-12-30T11:00:00"))));
        assertThat(outside.code()).isEqualTo("PLAN_ITEM_OUT_OF_PERIOD");

        Res overlap = call(HttpMethod.POST, "/api/plans", me, plan(List.of(
                item(null, 0, museum, "2026-12-28T10:00:00", "2026-12-28T12:00:00"),
                item(null, 1, market, "2026-12-28T11:30:00", "2026-12-28T13:00:00"))));
        assertThat(overlap.status()).isEqualTo(400);
        assertThat(overlap.code()).isEqualTo("PLAN_ITEM_TIME_OVERLAP");

        Res noPlace = call(HttpMethod.POST, "/api/plans", me,
                plan(List.of(item(null, 0, 999_999_999, "2026-12-28T10:00:00", "2026-12-28T11:00:00"))));
        assertThat(noPlace.code()).isEqualTo("PLACE_NOT_FOUND");

        Map<String, Object> noTitle = plan(List.of());
        noTitle.put("title", " ");
        assertThat(call(HttpMethod.POST, "/api/plans", me, noTitle).code()).isEqualTo("INVALID_REQUEST");
    }

    @Test
    void 끝과_시작이_맞닿은_항목은_겹침이_아니다() {
        Res res = call(HttpMethod.POST, "/api/plans", join(), plan(List.of(
                item(null, 0, museum, "2026-12-28T10:00:00", "2026-12-28T12:00:00"),
                item(null, 1, market, "2026-12-28T12:00:00", "2026-12-28T13:00:00"))));
        assertThat(res.status()).isEqualTo(200);
    }

    // ---- 권한 ----

    @Test
    void 로그인_없이는_401_남의_일정은_403_없는_일정은_404() {
        User me = join();
        int planId = createDefault(me).planId();

        assertThat(call(HttpMethod.GET, "/api/plans", null, null).status()).isEqualTo(401);
        Res other = call(HttpMethod.GET, "/api/plans/" + planId, join(), null);
        assertThat(other.status()).isEqualTo(403);
        assertThat(call(HttpMethod.DELETE, "/api/plans/" + planId, join(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/plans/999999999", me, null).code()).isEqualTo("PLAN_NOT_FOUND");
    }

    // ---- B1 목록 ----

    @Test
    void 내_일정만_최근_것부터_쪽으로_나눠_보여준다() {
        User me = join();
        createDefault(me);
        int second = createDefault(me).planId();
        createDefault(join());

        Res page1 = call(HttpMethod.GET, "/api/plans?page=1&size=1", me, null);

        assertThat(page1.status()).isEqualTo(200);
        assertThat(page1.body()).containsEntry("total", 2).containsEntry("size", 1);
        assertThat(page1.items()).singleElement()
                .satisfies(p -> assertThat(p).containsEntry("planId", second).containsEntry("itemCount", 2));
    }

    // ---- B4 수정 ----

    @Test
    void 항목을_통째로_보내면_고치고_넣고_빠진_것은_지운다() {
        User me = join();
        Res created = createDefault(me);
        int keepId = (Integer) created.items().get(0).get("planItemId");

        Map<String, Object> kept = item(keepId, 0, museum, "2026-12-28T13:00:00", "2026-12-28T15:00:00");
        Map<String, Object> added = item(null, 1, market, "2026-12-28T16:00:00", "2026-12-28T17:00:00");
        Map<String, Object> body = plan(List.of(kept, added));
        body.put("title", "고친 제목");
        body.put("version", 0);

        Res res = call(HttpMethod.PUT, "/api/plans/" + created.planId(), me, body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("title", "고친 제목").containsEntry("version", 1);
        assertThat(res.items()).hasSize(2);
        assertThat(res.items().get(0)).containsEntry("planItemId", keepId).containsEntry("startAt", "2026-12-28T13:00:00");
        assertThat(res.items()).noneMatch(it -> "광장시장".equals(it.get("placeName")) && it.get("dayNo").equals(2));
    }

    @Test
    void 옛_version_으로_고치면_409() {
        User me = join();
        Res created = createDefault(me);
        Map<String, Object> body = plan(List.of());
        body.put("version", 0);
        assertThat(call(HttpMethod.PUT, "/api/plans/" + created.planId(), me, body).status()).isEqualTo(200);

        Res stale = call(HttpMethod.PUT, "/api/plans/" + created.planId(), me, body);

        assertThat(stale.status()).isEqualTo(409);
        assertThat(stale.code()).isEqualTo("PLAN_VERSION_CONFLICT");
    }

    @Test
    void 다른_일정의_항목_ID_를_보내면_400() {
        User me = join();
        Res mine = createDefault(me);
        Res others = createDefault(join());
        int foreignId = (Integer) others.items().get(0).get("planItemId");
        Map<String, Object> body = plan(List.of(item(foreignId, 0, museum, "2026-12-28T10:00:00", "2026-12-28T11:00:00")));
        body.put("version", 0);

        assertThat(call(HttpMethod.PUT, "/api/plans/" + mine.planId(), me, body).code()).isEqualTo("PLAN_ITEM_NOT_FOUND");
    }

    @Test
    void 동행_요청에_들어간_항목은_메모만_고칠_수_있고_뺄_수_없다() {
        User me = join();
        Res created = createDefault(me);
        int planId = created.planId();
        int lockedId = (Integer) created.items().get(0).get("planItemId");
        int otherId = (Integer) created.items().get(1).get("planItemId");
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '같이 가요', 'HISTORY')",
                planId, me.id());
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, lockedId);

        assertThat(call(HttpMethod.GET, "/api/plans/" + planId, me, null).items().get(0)).containsEntry("locked", true);

        // 시간을 바꾸면 409
        Map<String, Object> moved = item(lockedId, 0, museum, "2026-12-28T11:00:00", "2026-12-28T12:00:00");
        Map<String, Object> other = item(otherId, 0, market, "2026-12-29T18:00:00", "2026-12-29T20:00:00");
        Map<String, Object> body = plan(List.of(moved, other));
        body.put("version", 0);
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, body).code()).isEqualTo("PLAN_ITEM_LOCKED");

        // 빼도 409
        Map<String, Object> dropped = plan(List.of(other));
        dropped.put("version", 0);
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, dropped).code()).isEqualTo("PLAN_ITEM_LOCKED");

        // 메모만 바꾸면 된다
        Map<String, Object> memo = item(lockedId, 0, museum, "2026-12-28T10:00:00", "2026-12-28T12:00:00");
        memo.put("memo", "입구에서 만나요");
        Map<String, Object> ok = plan(new ArrayList<>(List.of(memo, other)));
        ok.put("version", 0);
        Res res = call(HttpMethod.PUT, "/api/plans/" + planId, me, ok);
        assertThat(res.status()).isEqualTo(200);
        assertThat(res.items().get(0)).containsEntry("memo", "입구에서 만나요");
    }

    @Test
    void 끝난_요청의_항목은_고칠_수_있지만_기록이_있어_뺄_수는_없다() {
        User me = join();
        Res created = createDefault(me);
        int planId = created.planId();
        int itemId = (Integer) created.items().get(0).get("planItemId");
        int otherId = (Integer) created.items().get(1).get("planItemId");
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '같이 가요', 'HISTORY')",
                planId, me.id());
        int appId = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'REJECTED')",
                postId, join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, itemId);

        assertThat(call(HttpMethod.GET, "/api/plans/" + planId, me, null).items().get(0)).containsEntry("locked", false);

        Map<String, Object> other = item(otherId, 0, market, "2026-12-29T18:00:00", "2026-12-29T20:00:00");
        Map<String, Object> moved = plan(List.of(item(itemId, 0, museum, "2026-12-28T11:00:00", "2026-12-28T12:00:00"), other));
        moved.put("version", 0);
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, moved).status()).isEqualTo(200);

        Map<String, Object> dropped = plan(List.of(other));
        dropped.put("version", 1);
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, dropped).code()).isEqualTo("PLAN_ITEM_REFERENCED");
    }

    @Test
    void 모집글이_있는_일정은_여행지와_통화를_바꿀_수_없다() {
        User me = join();
        Res created = createDefault(me);
        int planId = created.planId();
        insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '같이 가요', 'HISTORY')", planId, me.id());
        List<Map<String, Object>> items = List.of(
                item((Integer) created.items().get(0).get("planItemId"), 0, museum, "2026-12-28T10:00:00", "2026-12-28T12:00:00"),
                item((Integer) created.items().get(1).get("planItemId"), 0, market, "2026-12-29T18:00:00", "2026-12-29T20:00:00"));

        Map<String, Object> currency = plan(items);
        currency.put("version", 0);
        currency.put("currency", "USD");
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, currency).code()).isEqualTo("PLAN_POST_FIXED");

        Map<String, Object> title = plan(items);
        title.put("version", 0);
        title.put("title", "제목만 바꿔요");
        assertThat(call(HttpMethod.PUT, "/api/plans/" + planId, me, title).status()).isEqualTo(200);
    }

    // ---- B5 삭제 ----

    @Test
    void 일정을_지우면_항목도_함께_지워진다() {
        User me = join();
        int planId = createDefault(me).planId();

        Res res = call(HttpMethod.DELETE, "/api/plans/" + planId, me, null);

        assertThat(res.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plan_items WHERE plan_id = ?", Integer.class, planId)).isZero();
        assertThat(call(HttpMethod.GET, "/api/plans/" + planId, me, null).status()).isEqualTo(404);
    }

    @Test
    void 모집글이_있는_일정은_지울_수_없다() {
        User me = join();
        int planId = createDefault(me).planId();
        insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '같이 가요', 'HISTORY')", planId, me.id());

        Res res = call(HttpMethod.DELETE, "/api/plans/" + planId, me, null);

        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("PLAN_HAS_POST");
    }
}
