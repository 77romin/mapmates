package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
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

/** 실제 서버와 MySQL(mapmates3_test) 로 동행 모집글 C1~C6 을 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MatePostApiTest {
    private static final String PASSWORD = "Trip2026!";
    // 항상 앞으로의 날짜를 쓴다
    private static final LocalDate DAY = LocalDate.now().plusDays(30);

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    RestClient client;
    int museum;
    int market;
    int areaCode;
    /** 이 실행에서 테스트들이 쓴 지역 코드 */
    static final java.util.Set<Integer> usedAreaCodes = java.util.concurrent.ConcurrentHashMap.newKeySet();

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list(String key) {
            return (List<Map<String, Object>>) body.get(key);
        }
    }

    record User(int id, String token) {
    }

    record PlanIds(int planId, int item1, int item2) {
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        // 다른 테스트와 섞이지 않게 이 테스트만 쓰는 지역 코드
        areaCode = 900 + (int) (Math.random() * 90);
        usedAreaCodes.add(areaCode);
        jdbc.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, '테스트도')", areaCode);
        museum = insert("INSERT INTO attractions (title, area_code, first_image1, latitude, longitude) "
                + "VALUES ('박물관', ?, 'https://example.com/m.jpg', 37.52, 126.98)", areaCode);
        market = insert("INSERT INTO attractions (title, area_code, latitude, longitude) VALUES ('시장', ?, 37.57, 126.99)", areaCode);
        jdbc.update("UPDATE mate_posts p JOIN plans pl ON pl.id = p.plan_id SET p.status = 'ENDED' WHERE pl.area_code = ?", areaCode);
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

    User join(boolean withProfile) {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD, "nickname", "m" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD)).retrieve().body(Map.class);
        User user = new User((Integer) joined.get("memberId"), (String) login.get("token"));
        if (withProfile) {
            call(HttpMethod.PUT, "/api/members/me/profile", user,
                    Map.of("gender", "FEMALE", "pace", 3, "interests", List.of("CULTURE")));
        }
        return user;
    }

    /** DAY 하루, 10~12시 박물관(1만 원)과 14~16시 시장(2만 원)이 있는 일정. */
    @SuppressWarnings("unchecked")
    PlanIds plan(User user) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", "하루 여행");
        body.put("areaCode", areaCode);
        body.put("startDate", DAY.toString());
        body.put("endDate", DAY.toString());
        body.put("items", List.of(
                Map.of("seq", 0, "attractionNo", museum, "startAt", DAY + "T10:00:00", "endAt", DAY + "T12:00:00",
                        "cost", 10000, "costKnown", true),
                Map.of("seq", 1, "attractionNo", market, "startAt", DAY + "T14:00:00", "endAt", DAY + "T16:00:00",
                        "cost", 20000, "costKnown", true)));
        Res res = call(HttpMethod.POST, "/api/plans", user, body);
        List<Map<String, Object>> items = (List<Map<String, Object>>) res.body().get("items");
        return new PlanIds((Integer) res.body().get("planId"), (Integer) items.get(0).get("planItemId"),
                (Integer) items.get(1).get("planItemId"));
    }

    Map<String, Object> post(PlanIds plan, List<Integer> publicIds, List<Integer> openIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("planId", plan.planId());
        body.put("title", "박물관 같이 가요");
        body.put("content", "천천히 봐요");
        body.put("category", "HISTORY");
        body.put("purpose", "SIGHTSEEING");
        body.put("deadlineAt", DAY.minusDays(1) + "T23:59:00");
        body.put("softPreferences", Map.of("preferredPace", 3));
        body.put("openChatUrl", "https://open.kakao.com/o/abc");
        body.put("publicPlanItemIds", publicIds);
        body.put("openPlanItemIds", openIds);
        return body;
    }

    int createPost(User host, PlanIds plan) {
        Res res = call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1(), plan.item2()),
                List.of(plan.item1(), plan.item2())));
        assertThat(res.status()).isEqualTo(200);
        return (Integer) res.body().get("postId");
    }

    // ---- C3 올리기 ----

    @Test
    void 모집글을_올리면_고른_일정이_공개되고_열린다() {
        User host = join(true);
        PlanIds plan = plan(host);

        Res res = call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item2())));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("status", "OPEN");
        Map<String, Object> item1 = jdbc.queryForMap("SELECT is_public, is_open FROM plan_items WHERE id = ?", plan.item1());
        Map<String, Object> item2 = jdbc.queryForMap("SELECT is_public, is_open FROM plan_items WHERE id = ?", plan.item2());
        assertThat(item1).containsEntry("is_public", true).containsEntry("is_open", false);
        assertThat(item2).containsEntry("is_public", true).containsEntry("is_open", true);

        // 같은 일정에 두 번은 안 된다
        Res again = call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1()), List.of(plan.item1())));
        assertThat(again.code()).isEqualTo("POST_ALREADY_EXISTS");
    }

    @Test
    void 모집글_올리기_규칙() {
        User noProfile = join(false);
        PlanIds plan0 = plan(noProfile);
        assertThat(call(HttpMethod.POST, "/api/mates", noProfile, post(plan0, List.of(plan0.item1()), List.of(plan0.item1())))
                .code()).isEqualTo("TRAVEL_PROFILE_REQUIRED");

        User host = join(true);
        PlanIds plan = plan(host);
        assertThat(call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1()), List.of(plan.item2())))
                .code()).isEqualTo("POST_ITEM_INVALID");
        assertThat(call(HttpMethod.POST, "/api/mates", join(true), post(plan, List.of(plan.item1()), List.of(plan.item1())))
                .status()).isEqualTo(403);
        Map<String, Object> noCategory = post(plan, List.of(plan.item1()), List.of(plan.item1()));
        noCategory.remove("category");
        assertThat(call(HttpMethod.POST, "/api/mates", host, noCategory).code()).isEqualTo("INVALID_REQUEST");
        Map<String, Object> pastDeadline = post(plan, List.of(plan.item1()), List.of(plan.item1()));
        pastDeadline.put("deadlineAt", "2020-01-01T00:00:00");
        assertThat(call(HttpMethod.POST, "/api/mates", host, pastDeadline).code()).isEqualTo("POST_DEADLINE_INVALID");
    }

    // ---- C1 목록 · C2 상세 ----

    @Test
    void 키워드는_제목_본문_공개_장소를_띄어쓰기_없이_찾는다() {
        User host = join(true);
        PlanIds plan = plan(host);
        // 시장은 비공개로 둔다
        call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1()), List.of(plan.item1())));
        String base = "/api/mates?areaCode=" + areaCode + "&keyword=";

        for (String hit : List.of("박물관같이", "천천히 봐", "박 물 관", "테스트")) {
            assertThat(call(HttpMethod.GET, base + hit, null, null).body()).as(hit).containsEntry("total", 1);
        }
        for (String miss : List.of("시장", "_", "없는말")) {
            assertThat(call(HttpMethod.GET, base + miss, null, null).body()).as(miss).containsEntry("total", 0);
        }
        assertThat(call(HttpMethod.GET, base + "가".repeat(51), null, null).status()).isEqualTo(400);
    }

    @Test
    void 목록은_조건에_맞는_모집중_글만_카드로_준다() {
        User host = join(true);
        int postId = createPost(host, plan(host));

        Res list = call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + "&date=" + DAY, null, null);

        assertThat(list.status()).isEqualTo(200);
        assertThat(list.body()).containsEntry("total", 1);
        Map<String, Object> card = list.list("items").get(0);
        assertThat(card).containsEntry("postId", postId).containsEntry("cityName", "테스트도")
                .containsEntry("estimatedCostKrw", 30000).containsEntry("openItemCount", 2)
                .containsEntry("partialAvailable", true).containsEntry("coverImageUrl", "https://example.com/m.jpg");
        assertThat(card.get("dates")).isEqualTo(List.of(DAY.toString()));
        assertThat((String) card.get("deadlineAt")).endsWith("Z");

        assertThat(call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + "&date=" + DAY.plusDays(1), null, null)
                .body()).containsEntry("total", 0);
        assertThat(call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + "&maxBudgetKrw=20000", null, null)
                .body()).containsEntry("total", 0);
        assertThat(call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + "&category=FOOD", null, null)
                .body()).containsEntry("total", 0);
    }

    @SuppressWarnings("unchecked")
    List<Integer> ids(String query) {
        Res res = call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + query, null, null);
        return ((List<Map<String, Object>>) res.body().get("items")).stream().map(m -> (Integer) m.get("postId")).toList();
    }

    @Test
    void 목록_필터_성별_목적_마감임박_지도범위_정렬() {
        // a: 성별 조건 없음, 목적 SIGHTSEEING, 마감 내일 이후 (기본값)
        User hostA = join(true);
        int a = createPost(hostA, plan(hostA));
        // b: 남성만, 목적 FOOD, 마감 12시간 뒤 (마감 임박)
        User hostB = join(true);
        PlanIds planB = plan(hostB);
        Map<String, Object> bodyB = post(planB, List.of(planB.item1(), planB.item2()), List.of(planB.item1(), planB.item2()));
        bodyB.put("preferredGender", "MALE");
        bodyB.put("purpose", "FOOD");
        int b = (Integer) call(HttpMethod.POST, "/api/mates", hostB, bodyB).body().get("postId");
        jdbc.update("UPDATE mate_posts SET deadline_at_utc = UTC_TIMESTAMP() + INTERVAL 12 HOUR WHERE id = ?", b);

        // 성별: 조건 없는 글도 "내가 지원할 수 있는 글"로 포함한다
        assertThat(ids("&gender=FEMALE")).containsExactly(a);
        assertThat(ids("&gender=MALE")).containsExactlyInAnyOrder(a, b);
        // 목적
        assertThat(ids("&purpose=FOOD")).containsExactly(b);
        // 마감 임박 제외
        assertThat(ids("&excludeClosingSoon=true")).containsExactly(a);
        // 정렬: 마감 빠른 순이면 b(12시간 뒤)가 먼저, 기본은 최신 글 먼저
        assertThat(ids("&sort=DEADLINE")).containsExactly(b, a);
        assertThat(ids("")).containsExactly(b, a);
        // 지도 범위: 박물관(37.52, 126.98)만 들어가는 범위
        assertThat(ids("&swLat=37.50&swLng=126.97&neLat=37.53&neLng=126.985")).containsExactlyInAnyOrder(a, b);
        assertThat(ids("&swLat=33.0&swLng=126.0&neLat=33.5&neLng=126.5")).isEmpty();
    }

    @Test
    void 비용을_모르는_일정이_있으면_카드_예상_비용은_null() {
        User host = join(true);
        PlanIds plan = plan(host);
        createPost(host, plan);
        jdbc.update("UPDATE plan_items SET cost_known = 0, cost = 0 WHERE id = ?", plan.item2());
        Map<String, Object> card = call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode, null, null).list("items").get(0);
        assertThat(card).containsEntry("estimatedCostKrw", null);
    }

    @Test
    void 정지된_회원의_글은_목록과_상세에서_빠지고_본인은_볼_수_있다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        jdbc.update("UPDATE members SET account_status = 'SUSPENDED' WHERE id = ?", host.id());

        assertThat(ids("")).isEmpty();
        assertThat(call(HttpMethod.GET, "/api/mates/" + postId, join(true), null).code()).isEqualTo("POST_NOT_FOUND");
        assertThat(call(HttpMethod.GET, "/api/mates/" + postId, null, null).code()).isEqualTo("POST_NOT_FOUND");
    }

    @Test
    void 신고된_댓글이_있는_글은_지울_수_없다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User writer = join(true);
        int commentId = insert("INSERT INTO mate_post_comments (post_id, member_id, content) VALUES (?, ?, '광고')", postId, writer.id());
        jdbc.update("INSERT INTO reports (reporter_id, reported_id, target_type, comment_id, reason) VALUES (?, ?, 'COMMENT', ?, 'OTHER')",
                host.id(), writer.id(), commentId);

        assertThat(call(HttpMethod.DELETE, "/api/mates/" + postId, host, null).code()).isEqualTo("POST_HAS_REPORTED_COMMENTS");
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null).status()).isEqualTo(200);
    }

    @Test
    void 일정_수정으로_열린_일정을_모두_없애면_모집글이_자동으로_닫힌다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        Map<String, Object> saved = call(HttpMethod.GET, "/api/plans/" + plan.planId(), host, null).body();

        // item1 은 지우고, item2 는 비공개로 바꾼다
        Map<String, Object> body = new HashMap<>();
        body.put("title", "하루 여행");
        body.put("areaCode", areaCode);
        body.put("startDate", DAY.toString());
        body.put("endDate", DAY.toString());
        body.put("version", saved.get("version"));
        body.put("items", List.of(Map.of("id", plan.item2(), "seq", 0, "attractionNo", market,
                "startAt", DAY + "T14:00:00", "endAt", DAY + "T16:00:00", "cost", 20000, "costKnown", true, "isPublic", false)));
        assertThat(call(HttpMethod.PUT, "/api/plans/" + plan.planId(), host, body).status()).isEqualTo(200);

        assertThat(jdbc.queryForObject("SELECT is_open FROM plan_items WHERE id = ?", Boolean.class, plan.item2())).isFalse();
        assertThat(jdbc.queryForMap("SELECT status, close_reason FROM mate_posts WHERE id = ?", postId))
                .containsEntry("status", "CLOSED").containsEntry("close_reason", "FULL");
        assertThat(ids("")).doesNotContain(postId);
    }

    @Test
    void 자동으로_닫힌_글도_모집자가_종료하면_다시_열리지_않게_된다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        jdbc.update("UPDATE mate_posts SET status = 'CLOSED', close_reason = 'FULL' WHERE id = ?", postId);

        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null).status()).isEqualTo(200);
        assertThat(jdbc.queryForMap("SELECT status, close_reason FROM mate_posts WHERE id = ?", postId))
                .containsEntry("status", "CLOSED").containsEntry("close_reason", null);
        // 한 번 더 누르면 이미 닫힌 글이다
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null).status()).isEqualTo(409);
    }

    @Test
    void 일정_수정으로_열린_일정이_남으면_모집글은_그대로_열려_있다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        Map<String, Object> saved = call(HttpMethod.GET, "/api/plans/" + plan.planId(), host, null).body();

        Map<String, Object> body = new HashMap<>();
        body.put("title", "하루 여행 (수정)");
        body.put("areaCode", areaCode);
        body.put("startDate", DAY.toString());
        body.put("endDate", DAY.toString());
        body.put("version", saved.get("version"));
        body.put("items", List.of(Map.of("id", plan.item2(), "seq", 0, "attractionNo", market,
                "startAt", DAY + "T14:00:00", "endAt", DAY + "T16:00:00", "cost", 20000, "costKnown", true, "isPublic", true)));
        assertThat(call(HttpMethod.PUT, "/api/plans/" + plan.planId(), host, body).status()).isEqualTo(200);

        assertThat(jdbc.queryForObject("SELECT status FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("OPEN");
    }

    @Test
    void 차단한_상대의_글은_목록에서_빠지고_상세는_403() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User viewer = join(true);
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", viewer.id(), host.id());

        assertThat(call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode, viewer, null).body()).containsEntry("total", 0);
        assertThat(call(HttpMethod.GET, "/api/mates/" + postId, viewer, null).code()).isEqualTo("BLOCKED_RELATION");
    }

    @Test
    void 상세는_공개_일정과_내_요청을_주고_수정용_값은_작성자에게만_준다() {
        User host = join(true);
        PlanIds plan = plan(host);
        Res created = call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item2()), List.of(plan.item2())));
        int postId = (Integer) created.body().get("postId");
        User mate = join(true);
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, mate.id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, plan.item2());

        Res asMate = call(HttpMethod.GET, "/api/mates/" + postId, mate, null);
        assertThat(asMate.status()).isEqualTo(200);
        assertThat(asMate.list("route")).singleElement()
                .satisfies(r -> assertThat(r).containsEntry("name", "시장").containsEntry("isOpen", true)
                        .containsEntry("startAt", DAY + "T14:00:00"));
        assertThat(asMate.body().get("hostView")).isNull();
        @SuppressWarnings("unchecked")
        Map<String, Object> my = (Map<String, Object>) asMate.body().get("myApplication");
        assertThat(my).containsEntry("applicationId", appId).containsEntry("status", "PENDING");

        Res asHost = call(HttpMethod.GET, "/api/mates/" + postId, host, null);
        assertThat(asHost.body()).containsEntry("mine", true);
        assertThat(asHost.body().get("hostView")).isNotNull();
        assertThat(call(HttpMethod.GET, "/api/mates/999999999", null, null).code()).isEqualTo("POST_NOT_FOUND");
    }

    // ---- C4 수정 ----

    @Test
    void 요청이_걸린_일정은_공개를_끌_수_없다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, join(true).id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, plan.item1());

        Res res = call(HttpMethod.PUT, "/api/mates/" + postId, host, post(plan, List.of(plan.item2()), List.of(plan.item2())));
        assertThat(res.code()).isEqualTo("POST_ITEM_IN_USE");

        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1()));
        body.put("title", "고친 제목");
        Res ok = call(HttpMethod.PUT, "/api/mates/" + postId, host, body);
        assertThat(ok.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT title FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("고친 제목");
        assertThat(jdbc.queryForObject("SELECT is_open FROM plan_items WHERE id = ?", Boolean.class, plan.item2())).isFalse();
    }

    @Test
    void 동행이_다_찬_글도_제목을_고칠_수_있다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        int appId = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')",
                postId, join(true).id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?), (?, ?)",
                appId, plan.item1(), appId, plan.item2());
        jdbc.update("UPDATE plan_items SET is_open = 0 WHERE id IN (?, ?)", plan.item1(), plan.item2());

        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1(), plan.item2()));
        body.put("title", "다 찼어요");
        Res res = call(HttpMethod.PUT, "/api/mates/" + postId, host, body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT title FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("다 찼어요");
    }

    @Test
    void 대기_요청이_걸린_지난_일정은_그대로_두고_고칠_수_있다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, join(true).id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, plan.item1());
        // 박물관 일정이 이미 시작했다고 친다
        jdbc.update("UPDATE plan_items SET start_at_utc = UTC_TIMESTAMP() - INTERVAL 1 HOUR WHERE id = ?", plan.item1());

        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1(), plan.item2()));
        body.put("title", "제목만 바꿔요");
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, body).status()).isEqualTo(200);
    }

    @Test
    void 열린_일정을_모두_닫으면_FULL로_닫히고_다시_열면_OPEN이_된다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, join(true).id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", appId, plan.item2());

        // 시장(item2)을 닫는다 → 남은 열린 일정이 박물관 하나
        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1()));
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, body).body()).containsEntry("status", "OPEN");
        // 닫힌 시장을 고른 대기 요청은 더 수락될 수 없으니 만료된다
        assertThat(jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, appId)).isEqualTo("EXPIRED");

        // 시장은 확정됐다고 친다 (확정된 일정은 다시 열지 않는다)
        int acc = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", postId, join(true).id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", acc, plan.item2());

        // 박물관도 닫고 확정된 시장만 열린 일정으로 보내면 열린 일정이 0개 → FULL 로 닫힌다
        Map<String, Object> closeAll = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item2()));
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, closeAll).body()).containsEntry("status", "CLOSED");
        assertThat(jdbc.queryForObject("SELECT close_reason FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("FULL");

        // 박물관을 다시 열면 OPEN 으로 돌아온다
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, body).body()).containsEntry("status", "OPEN");
        assertThat(jdbc.queryForObject("SELECT close_reason FROM mate_posts WHERE id = ?", String.class, postId)).isNull();
    }

    @Test
    void 마감이_지난_글도_마감을_그대로_두면_제목을_고칠_수_있다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);
        jdbc.update("UPDATE mate_posts SET deadline_at_utc = '2020-01-01 00:00:00' WHERE id = ?", postId);

        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1(), plan.item2()));
        body.put("title", "마감 뒤 수정");
        // 서울 일정이라 2020-01-01 00:00 UTC = 09:00 현지
        body.put("deadlineAt", "2020-01-01T09:00:00");
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, body).status()).isEqualTo(200);
        // 다른 지난 시각으로 바꾸는 건 여전히 막는다
        body.put("deadlineAt", "2020-01-02T09:00:00");
        assertThat(call(HttpMethod.PUT, "/api/mates/" + postId, host, body).code()).isEqualTo("POST_DEADLINE_INVALID");
    }

    @Test
    void 마감_임박_제외는_마감이_없는_글을_빼지_않는다() {
        User host = join(true);
        PlanIds plan = plan(host);
        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1(), plan.item2()));
        body.remove("deadlineAt");
        int postId = (Integer) call(HttpMethod.POST, "/api/mates", host, body).body().get("postId");
        Res list = call(HttpMethod.GET, "/api/mates?areaCode=" + areaCode + "&excludeClosingSoon=true", null, null);
        assertThat(list.body().get("total")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT deadline_at_utc IS NULL FROM mate_posts WHERE id = ?", Boolean.class, postId)).isTrue();
    }

    // ---- C5 종료 · C6 삭제 ----

    @Test
    void 모집을_종료하면_대기_요청은_만료된다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        int appId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, join(true).id());

        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/close", join(true), null).status()).isEqualTo(403);
        Res res = call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null);

        assertThat(res.body()).containsEntry("status", "CLOSED");
        assertThat(jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, appId)).isEqualTo("EXPIRED");
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null).code()).isEqualTo("POST_CLOSED");
    }

    @Test
    void 요청이_없는_글만_지울_수_있고_지우면_일정_공개가_꺼진다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);

        assertThat(call(HttpMethod.DELETE, "/api/mates/" + postId, host, null).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mate_posts WHERE id = ?", Integer.class, postId)).isZero();
        assertThat(jdbc.queryForObject("SELECT is_public FROM plan_items WHERE id = ?", Boolean.class, plan.item1())).isFalse();

        PlanIds plan2 = plan(host);
        int postId2 = createPost(host, plan2);
        insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId2, join(true).id());
        assertThat(call(HttpMethod.DELETE, "/api/mates/" + postId2, host, null).code()).isEqualTo("POST_HAS_APPLICATIONS");
    }

    // ---- C10~C12 댓글 ----

    Res comment(User user, int postId, String content, Integer parentId) {
        Map<String, Object> body = new HashMap<>();
        body.put("content", content);
        body.put("parentId", parentId);
        return call(HttpMethod.POST, "/api/mates/" + postId + "/comments", user, body);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 댓글과_답글을_쓰고_목록은_댓글_안에_답글을_넣는다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User guest = join(true);

        int c1 = (Integer) comment(guest, postId, "  기온은 몇 시쯤 가세요?  ", null).body().get("commentId");
        int r1 = (Integer) comment(host, postId, "2시쯤이에요!", c1).body().get("commentId");
        comment(guest, postId, "두 번째 댓글", null);

        Res list = call(HttpMethod.GET, "/api/mates/" + postId + "/comments", guest, null);
        assertThat(list.body()).containsEntry("total", 2);
        Map<String, Object> first = list.list("items").get(0);
        assertThat(first).containsEntry("commentId", c1).containsEntry("content", "기온은 몇 시쯤 가세요?")
                .containsEntry("isMine", true).containsEntry("isAuthor", false).containsEntry("deleted", false);
        List<Map<String, Object>> replies = (List<Map<String, Object>>) first.get("replies");
        assertThat(replies).hasSize(1);
        assertThat(replies.get(0)).containsEntry("commentId", r1).containsEntry("isAuthor", true).containsEntry("isMine", false);
        assertThat((Map<String, Object>) replies.get(0).get("author")).containsEntry("memberId", host.id());

        // 쪽 나누기는 댓글 기준이다
        Res page2 = call(HttpMethod.GET, "/api/mates/" + postId + "/comments?page=2&size=1", null, null);
        assertThat(page2.list("items")).hasSize(1);
        assertThat(page2.list("items").get(0)).containsEntry("content", "두 번째 댓글").containsEntry("isMine", false);

        // 목록 카드의 댓글 수
        assertThat(call(HttpMethod.GET, "/api/mates/" + postId, null, null).body()).containsEntry("commentCount", 3);
    }

    @Test
    void 댓글_쓰기_규칙() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User guest = join(true);
        int c1 = (Integer) comment(guest, postId, "질문 있어요", null).body().get("commentId");
        int r1 = (Integer) comment(host, postId, "네", c1).body().get("commentId");

        assertThat(comment(null, postId, "로그인 안 함", null).status()).isEqualTo(401);
        assertThat(comment(guest, postId, "   ", null).status()).isEqualTo(400);
        assertThat(comment(guest, postId, "가".repeat(501), null).status()).isEqualTo(400);
        assertThat(comment(guest, postId, "답글에 답글", r1).code()).isEqualTo("REPLY_DEPTH_EXCEEDED");
        assertThat(comment(guest, postId, "없는 댓글", 999999999).code()).isEqualTo("COMMENT_NOT_FOUND");
        assertThat(comment(guest, 999999999, "없는 글", null).code()).isEqualTo("POST_NOT_FOUND");

        // 다른 글의 댓글에는 답글을 달 수 없다
        int otherPost = createPost(host, plan(host));
        assertThat(comment(guest, otherPost, "엉뚱한 답글", c1).code()).isEqualTo("COMMENT_NOT_FOUND");
    }

    @Test
    void 댓글을_지우면_내용만_숨고_답글은_남는다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User guest = join(true);
        int c1 = (Integer) comment(guest, postId, "지울 댓글", null).body().get("commentId");
        comment(host, postId, "답글", c1);
        int lonely = (Integer) comment(guest, postId, "답글 없는 댓글", null).body().get("commentId");
        String path = "/api/mates/" + postId + "/comments/";

        assertThat(call(HttpMethod.DELETE, path + c1, host, null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.DELETE, path + c1, guest, null).status()).isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, path + c1, guest, null).status()).isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, path + lonely, guest, null).status()).isEqualTo(200);

        Res list = call(HttpMethod.GET, "/api/mates/" + postId + "/comments", null, null);
        // 답글이 없는 지운 댓글은 목록에서 빠진다
        assertThat(list.body()).containsEntry("total", 1);
        assertThat(list.list("items").get(0)).containsEntry("commentId", c1).containsEntry("deleted", true)
                .containsEntry("content", null);
        assertThat(comment(host, postId, "지운 댓글에 답글", c1).code()).isEqualTo("COMMENT_DELETED");
        assertThat(call(HttpMethod.DELETE, "/api/mates/" + postId + "/comments/999999999", guest, null).code())
                .isEqualTo("COMMENT_NOT_FOUND");
    }

    @Test
    void 차단_관계면_서로의_댓글이_안_보이고_답글도_못_단다() {
        User host = join(true);
        int postId = createPost(host, plan(host));
        User a = join(true);
        User b = join(true);
        int aComment = (Integer) comment(a, postId, "A 댓글", null).body().get("commentId");
        comment(b, postId, "B 댓글", null);
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", b.id(), a.id());

        Res seenByB = call(HttpMethod.GET, "/api/mates/" + postId + "/comments", b, null);
        assertThat(seenByB.body()).containsEntry("total", 1);
        assertThat(seenByB.list("items").get(0)).containsEntry("content", "B 댓글");
        assertThat(comment(b, postId, "답글", aComment).code()).isEqualTo("BLOCKED_RELATION");

        // 모집자와 차단 관계면 댓글 목록도 쓰기도 막힌다
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", host.id(), b.id());
        assertThat(call(HttpMethod.GET, "/api/mates/" + postId + "/comments", b, null).code()).isEqualTo("BLOCKED_RELATION");
        assertThat(comment(b, postId, "또 댓글", null).code()).isEqualTo("BLOCKED_RELATION");
    }

    // ---- C13 지역별 모집 수 ----

    @Test
    @SuppressWarnings("unchecked")
    void 지역별_모집_수는_모집중_글을_지역별로_많은_순서로_센다() {
        // 지역이 20개까지만 나오니 테스트용 지역(900~989)에 남은 글을 치운다. 모집 중인 글을 통째로 닫으면
        // 같은 테스트 DB 를 쓰는 다른 실행의 글까지 닫히니, 이 실행이 쓴 지역의 글과 10분 넘게 묵은 글만 닫는다
        usedAreaCodes.remove(areaCode);
        if (!usedAreaCodes.isEmpty()) {
            jdbc.update("UPDATE mate_posts p JOIN plans pl ON pl.id = p.plan_id SET p.status = 'ENDED' WHERE p.status = 'OPEN' AND pl.area_code IN ("
                    + usedAreaCodes.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")) + ")");
        }
        jdbc.update("UPDATE mate_posts p JOIN plans pl ON pl.id = p.plan_id SET p.status = 'ENDED' WHERE p.status = 'OPEN' "
                + "AND pl.area_code BETWEEN 900 AND 989 AND p.created_at_utc < UTC_TIMESTAMP() - INTERVAL 10 MINUTE");
        User host = join(true);
        createPost(host, plan(host));
        createPost(host, plan(host));
        int closed = createPost(host, plan(host));
        call(HttpMethod.POST, "/api/mates/" + closed + "/close", host, null);

        // 다른 지역이 같이 나올 수 있으니 이 테스트의 지역만 골라 본다
        List<Map<String, Object>> items = regionCountsOfMyArea(null);
        assertThat(items).hasSize(1);
        assertThat(items.get(0)).containsEntry("areaCode", areaCode).containsEntry("cityId", null)
                .containsEntry("countryCode", "KR").containsEntry("name", "테스트도").containsEntry("openCount", 2);

        // 차단한 모집자의 글은 세지 않는다
        User viewer = join(true);
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", viewer.id(), host.id());
        assertThat(regionCountsOfMyArea(viewer)).isEmpty();
    }

    List<Map<String, Object>> regionCountsOfMyArea(User viewer) {
        return call(HttpMethod.GET, "/api/mates/region-counts?size=20", viewer, null).list("items").stream()
                .filter(item -> Integer.valueOf(areaCode).equals(item.get("areaCode"))).toList();
    }

    // ---- 모집 자동 마감 배치 ----

    @Autowired
    com.ssafy.mapmates.service.MatePostService matePostService;

    @Test
    void 자동_마감은_마감이_지난_글을_닫고_일정이_끝난_글을_종료한다() {
        User host = join(true);
        int deadlinePassed = createPost(host, plan(host));
        int app1 = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", deadlinePassed, join(true).id());
        jdbc.update("UPDATE mate_posts SET deadline_at_utc = UTC_TIMESTAMP() - INTERVAL 1 MINUTE WHERE id = ?", deadlinePassed);

        PlanIds finishedPlan = plan(host);
        int finished = createPost(host, finishedPlan);
        int app2 = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", finished, join(true).id());
        jdbc.update("UPDATE plan_items SET start_at_utc = UTC_TIMESTAMP() - INTERVAL 3 HOUR, end_at_utc = UTC_TIMESTAMP() - INTERVAL 2 HOUR "
                + "WHERE plan_id = ?", finishedPlan.planId());

        int stillOpen = createPost(host, plan(host));

        matePostService.autoClose();

        assertThat(status(deadlinePassed)).isEqualTo("CLOSED");
        assertThat(status(finished)).isEqualTo("ENDED");
        assertThat(status(stillOpen)).isEqualTo("OPEN");
        assertThat(jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, app1)).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, app2)).isEqualTo("EXPIRED");

        // 다시 돌려도 같다. 닫힌 글도 일정이 끝나면 ENDED 가 된다
        jdbc.update("UPDATE plan_items pi JOIN mate_posts p ON p.plan_id = pi.plan_id "
                + "SET pi.start_at_utc = UTC_TIMESTAMP() - INTERVAL 3 HOUR, pi.end_at_utc = UTC_TIMESTAMP() - INTERVAL 2 HOUR WHERE p.id = ?",
                deadlinePassed);
        matePostService.autoClose();
        matePostService.autoClose();
        assertThat(status(deadlinePassed)).isEqualTo("ENDED");
        assertThat(status(finished)).isEqualTo("ENDED");
        assertThat(status(stillOpen)).isEqualTo("OPEN");
    }

    String status(int postId) {
        return jdbc.queryForObject("SELECT status FROM mate_posts WHERE id = ?", String.class, postId);
    }
}
