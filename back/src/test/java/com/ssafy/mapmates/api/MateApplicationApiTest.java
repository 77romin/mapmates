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

/** 실제 서버와 MySQL(mapmates3_test) 로 동행 요청 D1~D3 을 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MateApplicationApiTest {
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

    int openPost(User host, PlanIds plan) {
        return createPost(host, plan);
    }

    // ---- D1 요청 ----

    @Test
    void 고른_일정으로_요청하면_대기_상태가_되고_두_번은_못_보낸다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = openPost(host, plan);
        User mate = join(true);

        Res res = call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate,
                Map.of("planItemIds", List.of(plan.item2()), "message", "시장만 같이 가요"));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("status", "PENDING");
        int appId = (Integer) res.body().get("applicationId");
        assertThat(jdbc.queryForList("SELECT plan_item_id FROM mate_application_items WHERE application_id = ?",
                Integer.class, appId)).containsExactly(plan.item2());

        Res again = call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of(plan.item1())));
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("APPLICATION_DUPLICATED");
    }

    @Test
    void 요청_규칙() {
        User host = join(true);
        PlanIds plan = plan(host);
        Res created = call(HttpMethod.POST, "/api/mates", host, post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item2())));
        int postId = (Integer) created.body().get("postId");
        User mate = join(true);

        // 내 모집글
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", host, Map.of("planItemIds", List.of(plan.item2())))
                .status()).isEqualTo(403);
        // 공개됐지만 닫힌 일정
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of(plan.item1())))
                .code()).isEqualTo("SLOT_FULL");
        // 이 모집글의 일정이 아님
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of(999_999_999)))
                .code()).isEqualTo("POST_ITEM_INVALID");
        // 빈 목록
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of())))
                .satisfies(r -> assertThat(r.status()).isEqualTo(400));
        // 차단 관계
        User blocked = join(true);
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", host.id(), blocked.id());
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", blocked, Map.of("planItemIds", List.of(plan.item2())))
                .code()).isEqualTo("BLOCKED_RELATION");
        // 마감된 글
        call(HttpMethod.POST, "/api/mates/" + postId + "/close", host, null);
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of(plan.item2())))
                .code()).isEqualTo("POST_CLOSED");
        assertThat(call(HttpMethod.POST, "/api/mates/999999999/apply", mate, Map.of("planItemIds", List.of(1)))
                .code()).isEqualTo("POST_NOT_FOUND");
    }

    @Test
    void 모집글의_성별_예산_조건이_안_맞으면_요청할_때_막는다() {
        User host = join(true);
        User mate = join(true); // 성향 성별 FEMALE
        PlanIds plan = plan(host);
        Map<String, Object> body = post(plan, List.of(plan.item1(), plan.item2()), List.of(plan.item1(), plan.item2()));
        body.put("preferredGender", "MALE");
        int malePost = (Integer) call(HttpMethod.POST, "/api/mates", host, body).body().get("postId");
        assertThat(call(HttpMethod.POST, "/api/mates/" + malePost + "/apply", mate, Map.of("planItemIds", List.of(plan.item1())))
                .code()).isEqualTo("HARD_CONDITION_MISMATCH");

        User host2 = join(true);
        PlanIds plan2 = plan(host2);
        Map<String, Object> budget = post(plan2, List.of(plan2.item1(), plan2.item2()), List.of(plan2.item1(), plan2.item2()));
        budget.put("maxBudgetKrw", 15000);
        int budgetPost = (Integer) call(HttpMethod.POST, "/api/mates", host2, budget).body().get("postId");
        // 시장(2만 원)은 최대 예산 1만 5천 원을 넘는다
        assertThat(call(HttpMethod.POST, "/api/mates/" + budgetPost + "/apply", mate, Map.of("planItemIds", List.of(plan2.item2())))
                .code()).isEqualTo("HARD_CONDITION_MISMATCH");
        // 박물관(1만 원)만 고르면 들어간다
        assertThat(call(HttpMethod.POST, "/api/mates/" + budgetPost + "/apply", mate, Map.of("planItemIds", List.of(plan2.item1())))
                .status()).isEqualTo(200);
    }

    @Test
    void 여행_성향이_없거나_모집자가_정지됐으면_요청할_수_없다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = createPost(host, plan);

        User noProfile = join(false);
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", noProfile, Map.of("planItemIds", List.of(plan.item1())))
                .code()).isEqualTo("TRAVEL_PROFILE_REQUIRED");

        jdbc.update("UPDATE members SET account_status = 'SUSPENDED' WHERE id = ?", host.id());
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", join(true), Map.of("planItemIds", List.of(plan.item1())))
                .code()).isEqualTo("POST_NOT_FOUND");
    }

    @Test
    void 추천에서_보낸_요청은_추천_결과에_보냈다고_남긴다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = openPost(host, plan);
        User mate = join(true);
        int runId = insert("INSERT INTO match_runs (member_id) VALUES (?)", mate.id());
        int resultId = insert("INSERT INTO match_results (run_id, post_id, rank_no, score_final) VALUES (?, ?, 1, 0.8)", runId, postId);
        int othersRun = insert("INSERT INTO match_runs (member_id) VALUES (?)", host.id());
        int othersResult = insert("INSERT INTO match_results (run_id, post_id, rank_no) VALUES (?, ?, 1)", othersRun, postId);

        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate,
                Map.of("planItemIds", List.of(plan.item1()), "matchResultId", othersResult)).status()).isEqualTo(403);
        Res res = call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate,
                Map.of("planItemIds", List.of(plan.item1()), "matchResultId", resultId));

        assertThat(res.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT applied FROM match_results WHERE id = ?", Boolean.class, resultId)).isTrue();

        // D2 보낸 요청에 추천 점수가 함께 나온다
        Res sent = call(HttpMethod.GET, "/api/mates/applications/sent", mate, null);
        assertThat(sent.body()).containsEntry("total", 1);
        Map<String, Object> one = sent.list("items").get(0);
        assertThat(one).containsEntry("postId", postId).containsEntry("status", "PENDING")
                .containsEntry("planItemIds", List.of(plan.item1()));
        assertThat((String) one.get("createdAt")).endsWith("Z");
        assertThat(one.get("match")).isNotNull();
    }

    // ---- D2 보낸 요청 · D3 취소 ----

    @Test
    void 대기_요청만_내가_취소할_수_있고_취소하면_다시_보낼_수_있다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = openPost(host, plan);
        User mate = join(true);
        int appId = (Integer) call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate,
                Map.of("planItemIds", List.of(plan.item1()))).body().get("applicationId");

        assertThat(call(HttpMethod.POST, "/api/mates/applications/" + appId + "/cancel", host, null).status()).isEqualTo(403);
        Res res = call(HttpMethod.POST, "/api/mates/applications/" + appId + "/cancel", mate, null);
        assertThat(res.body()).containsEntry("status", "CANCELED");
        assertThat(call(HttpMethod.POST, "/api/mates/applications/" + appId + "/cancel", mate, null).code())
                .isEqualTo("APPLICATION_NOT_PENDING");

        assertThat(call(HttpMethod.GET, "/api/mates/applications/sent?status=CANCELED", mate, null).body())
                .containsEntry("total", 1);
        assertThat(call(HttpMethod.GET, "/api/mates/applications/sent?status=PENDING", mate, null).body())
                .containsEntry("total", 0);
        assertThat(call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate, Map.of("planItemIds", List.of(plan.item1())))
                .status()).isEqualTo(200);
        assertThat(call(HttpMethod.POST, "/api/mates/applications/999999999/cancel", mate, null).code())
                .isEqualTo("APPLICATION_NOT_FOUND");
    }

    @Test
    void 요청을_수락하면_고른_일정이_닫힌다() {
        User host = join(true);
        PlanIds plan = plan(host);
        int postId = openPost(host, plan);
        User mate = join(true);
        int appId = (Integer) call(HttpMethod.POST, "/api/mates/" + postId + "/apply", mate,
                Map.of("planItemIds", List.of(plan.item1()))).body().get("applicationId");

        // 강민 담당 D5 와 이어지는지 확인
        Res accepted = call(HttpMethod.POST, "/api/mates/applications/" + appId + "/accept", host, null);

        assertThat(accepted.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT is_open FROM plan_items WHERE id = ?", Boolean.class, plan.item1())).isFalse();
        assertThat(jdbc.queryForObject("SELECT status FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("OPEN");
    }
}
