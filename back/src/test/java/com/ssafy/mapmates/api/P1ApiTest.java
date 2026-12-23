package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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

import com.ssafy.mapmates.service.ReviewService;

/**
 * 실제 서버와 MySQL(mapmates3_test) 로 P1 기능을 확인한다:
 * 평가·여권·마일리지·여행 지도 (F1~F4), 차단 해제·목록 (G3, G4), 관리자 기능 (H6~H10).
 * 모집글과 요청을 만드는 API 는 다른 담당이라, 그 데이터는 DB 에 직접 넣는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class P1ApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ReviewService reviewService;

    RestClient client;
    int attractionNo;
    int kyotoId;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items() {
            return (List<Map<String, Object>>) body.get("items");
        }
    }

    record User(int id, String token, String nickname, String email) {
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        attractionNo = insert("INSERT INTO attractions (title, country_code) VALUES (?, 'JP')", "니시키 시장");
        jdbc.update("INSERT IGNORE INTO countries (country_code, name_ko, name_en) VALUES ('JP', '일본', 'Japan')");
        jdbc.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (1, '서울')");
        jdbc.update("INSERT IGNORE INTO cities (country_code, name_ko, name_en, latitude, longitude, time_zone) "
                + "VALUES ('JP', '교토', 'Kyoto', 35.0, 135.7, 'Asia/Tokyo')");
        kyotoId = jdbc.queryForObject("SELECT city_id FROM cities WHERE country_code = 'JP' AND name_en = 'Kyoto'", Integer.class);
    }

    // ---- 도우미 ----

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, User user, Object body) {
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (user != null) spec.header("Authorization", "Bearer " + user.token());
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    Res get(String path, User user) {
        return call(HttpMethod.GET, path, user, null);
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
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", id + "@example.com", "password", PASSWORD, "nickname", "t" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        return login((Integer) joined.get("memberId"), id);
    }

    User login(int memberId, String id) {
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", id + "@example.com", "password", PASSWORD)).retrieve().body(Map.class);
        return new User(memberId, (String) login.get("token"), "t" + id, id + "@example.com");
    }

    /** 관리자는 가입한 뒤 DB 에서 역할을 바꾸고 다시 로그인한다. */
    User admin() {
        User user = join();
        jdbc.update("UPDATE members SET role = 'ADMIN' WHERE id = ?", user.id());
        return login(user.id(), user.email().replace("@example.com", ""));
    }

    static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }

    /** 일정이 이미 끝난 확정 동행. cityId 와 areaCode 로 여행지를 정한다. */
    int companion(User host, User mate, Integer cityId, Integer areaCode) {
        int planId = insert("INSERT INTO plans (member_id, title, time_zone, city_id, area_code) VALUES (?, '여행', ?, ?, ?)",
                host.id(), cityId != null ? "Asia/Tokyo" : "Asia/Seoul", cityId, areaCode);
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행 구해요', 'FOOD')",
                planId, host.id());
        // 이미 시작한 일정은 수락할 수 없어서, 앞날의 일정으로 수락한 뒤에 끝난 것으로 바꾼다
        LocalDateTime start = utcNow().plusDays(3);
        int itemId = insert("INSERT INTO plan_items (plan_id, attraction_no, start_at_utc, end_at_utc, is_public, is_open) "
                + "VALUES (?, ?, ?, ?, 1, 1)", planId, attractionNo, start, start.plusHours(2));
        int applicationId = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", postId, mate.id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", applicationId, itemId);
        assertThat(call(HttpMethod.POST, "/api/mates/applications/" + applicationId + "/accept", host, null).status()).isEqualTo(200);
        LocalDateTime end = utcNow().minusHours(3);
        jdbc.update("UPDATE plan_items SET start_at_utc = ?, end_at_utc = ? WHERE id = ?", end.minusHours(2), end, itemId);
        return applicationId;
    }

    /** 두 사람이 모두 완료를 누른 동행. */
    int completed(User host, User mate, Integer cityId, Integer areaCode) {
        int applicationId = companion(host, mate, cityId, areaCode);
        assertThat(call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/complete", host, null).status()).isEqualTo(200);
        Res done = call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/complete", mate, null);
        assertThat(done.body()).containsEntry("status", "COMPLETED");
        return applicationId;
    }

    static Map<String, Object> scores(int promise, int manner, int communication, int participation, int rejoin) {
        return new HashMap<>(Map.of("promise", promise, "manner", manner, "communication", communication,
                "participation", participation, "rejoin", rejoin, "comment", "시장 맛집 덕분에 즐거웠어요"));
    }

    Res review(int applicationId, User user, Map<String, Object> body) {
        return call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/reviews", user, body);
    }

    Map<String, Object> member(int id) {
        return jdbc.queryForMap("SELECT review_count, avg_score, adjusted_score, grade, total_mileage, account_status FROM members WHERE id = ?", id);
    }

    Map<String, Object> companionOf(User user, int applicationId) {
        return get("/api/mates/companions?status=COMPLETED", user).items().stream()
                .filter(c -> c.get("applicationId").equals(applicationId)).findFirst().orElseThrow();
    }

    // ---- UC21 마일리지 적립, F3 ----

    @Test
    void 두_사람이_완료하면_각자_100_마일리지를_한_번만_받는다() {
        User host = join();
        User mate = join();
        int applicationId = companion(host, mate, kyotoId, null);

        call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/complete", host, null);
        assertThat(member(host.id())).containsEntry("total_mileage", 0);
        call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/complete", mate, null);
        assertThat(member(host.id())).containsEntry("total_mileage", 100);
        assertThat(member(mate.id())).containsEntry("total_mileage", 100);
        // 이미 완료된 동행을 다시 눌러도 더 쌓이지 않는다
        assertThat(call(HttpMethod.POST, "/api/mates/companions/" + applicationId + "/complete", mate, null).status()).isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mileage_ledger WHERE application_id = ?", Integer.class, applicationId))
                .isEqualTo(2);

        Res history = get("/api/members/me/mileage", mate);
        assertThat(history.status()).isEqualTo(200);
        assertThat(history.body()).containsEntry("total", 1).containsEntry("page", 1);
        assertThat(history.items().get(0)).containsEntry("applicationId", applicationId).containsEntry("eventType", "EARN")
                .containsEntry("amount", 100);
        assertThat((String) history.items().get(0).get("createdAt")).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*\\+09:00");
        assertThat(get("/api/members/me/mileage", null).status()).isEqualTo(401);
    }

    // ---- F1 평가 ----

    @Test
    void 평가는_두_사람이_모두_써야_공개되고_평점에_들어간다() {
        User host = join();
        User mate = join();
        int applicationId = completed(host, mate, kyotoId, null);
        assertThat(companionOf(host, applicationId)).containsEntry("canReview", true).containsEntry("myReviewed", false);

        // 가중치 30·30·20·10·10: (5*30 + 5*30 + 4*20 + 4*10 + 5*10) / 5 = 94
        Res first = review(applicationId, host, scores(5, 5, 4, 4, 5));
        assertThat(first.status()).isEqualTo(200);
        assertThat(first.body()).containsEntry("score", 94).containsEntry("published", false).containsEntry("applicationId", applicationId);
        // 한쪽만 썼을 때는 상대에게 보이지 않고 평점도 그대로다
        assertThat(companionOf(mate, applicationId).get("receivedReview")).isNull();
        assertThat(member(mate.id())).containsEntry("review_count", 0).containsEntry("grade", "BEGINNER");
        assertThat(companionOf(host, applicationId)).containsEntry("canReview", false).containsEntry("myReviewed", true);

        Res second = review(applicationId, mate, scores(3, 3, 3, 3, 3));
        assertThat(second.body()).containsEntry("score", 60).containsEntry("published", true);

        // 보정 점수: 70점 평가 5건을 미리 받은 것으로 친다. (350 + 94) / 6 = 74.00
        Map<String, Object> mateStats = member(mate.id());
        assertThat(mateStats).containsEntry("review_count", 1).containsEntry("grade", "BEGINNER");
        assertThat((BigDecimal) mateStats.get("avg_score")).isEqualByComparingTo("94");
        assertThat((BigDecimal) mateStats.get("adjusted_score")).isEqualByComparingTo("74");
        assertThat((BigDecimal) member(host.id()).get("adjusted_score")).isEqualByComparingTo("68.33");
        @SuppressWarnings("unchecked")
        Map<String, Object> received = (Map<String, Object>) companionOf(mate, applicationId).get("receivedReview");
        assertThat(received).containsEntry("score", 94).containsEntry("comment", "시장 맛집 덕분에 즐거웠어요")
                .containsEntry("reviewId", first.body().get("reviewId"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 받은_평가는_받은_사람만_공개된_뒤에_신고할_수_있다() {
        User host = join();
        User mate = join();
        User stranger = join();
        int applicationId = completed(host, mate, kyotoId, null);
        int reviewId = (Integer) review(applicationId, host, scores(1, 1, 1, 1, 1)).body().get("reviewId");
        Map<String, Object> body = Map.of("reportedId", host.id(), "targetType", "REVIEW", "reviewId", reviewId,
                "applicationId", applicationId, "reason", "ABUSE", "detail", "사실과 달라요");

        // 한쪽만 써서 아직 공개되지 않은 평가는 받은 사람에게도 보이지 않으니 신고할 수 없다
        assertThat(call(HttpMethod.POST, "/api/reports", mate, body).code()).isEqualTo("REPORT_TARGET_NOT_FOUND");
        review(applicationId, mate, scores(5, 5, 5, 5, 5));

        // 남이 받은 평가는 번호를 알아도 신고할 수 없다
        Map<String, Object> fromStranger = new HashMap<>(body);
        fromStranger.remove("applicationId");
        assertThat(call(HttpMethod.POST, "/api/reports", stranger, fromStranger).code()).isEqualTo("REPORT_TARGET_NOT_FOUND");

        // 받은 사람은 동행 목록에서 받은 평가 번호로 신고한다
        Map<String, Object> received = (Map<String, Object>) companionOf(mate, applicationId).get("receivedReview");
        assertThat(received).containsEntry("reviewId", reviewId);
        Res report = call(HttpMethod.POST, "/api/reports", mate, body);
        assertThat(report.status()).isEqualTo(200);
        assertThat(jdbc.queryForMap("SELECT target_type, review_id, application_id FROM reports WHERE id = ?", report.body().get("reportId")))
                .containsEntry("target_type", "REVIEW").containsEntry("review_id", reviewId).containsEntry("application_id", applicationId);
        assertThat(call(HttpMethod.POST, "/api/reports", mate, body).code()).isEqualTo("REPORT_DUPLICATED");
    }

    @Test
    void 평가할_수_없는_경우를_막는다() {
        User host = join();
        User mate = join();
        User other = join();
        // 시간이 겹치는 일정은 수락되지 않으므로, 완료 전 동행은 다른 두 사람으로 만든다
        User waiting = join();
        int accepted = companion(waiting, join(), kyotoId, null);

        assertThat(review(accepted, waiting, scores(5, 5, 5, 5, 5)).code()).isEqualTo("REVIEW_NOT_ALLOWED");
        assertThat(review(999999, host, scores(5, 5, 5, 5, 5)).code()).isEqualTo("APPLICATION_NOT_FOUND");

        int applicationId = completed(host, mate, kyotoId, null);
        assertThat(review(applicationId, other, scores(5, 5, 5, 5, 5)).status()).isEqualTo(403);
        assertThat(review(applicationId, null, scores(5, 5, 5, 5, 5)).status()).isEqualTo(401);
        assertThat(review(applicationId, host, scores(6, 5, 5, 5, 5)).code()).isEqualTo("INVALID_REQUEST");
        assertThat(review(applicationId, host, scores(0, 5, 5, 5, 5)).code()).isEqualTo("INVALID_REQUEST");
        Map<String, Object> missing = scores(5, 5, 5, 5, 5);
        missing.remove("rejoin");
        assertThat(review(applicationId, host, missing).code()).isEqualTo("INVALID_REQUEST");
        Map<String, Object> longComment = scores(5, 5, 5, 5, 5);
        longComment.put("comment", "가".repeat(301));
        assertThat(review(applicationId, host, longComment).code()).isEqualTo("INVALID_REQUEST");

        assertThat(review(applicationId, host, scores(5, 5, 5, 5, 5)).status()).isEqualTo(200);
        Res again = review(applicationId, host, scores(1, 1, 1, 1, 1));
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("REVIEW_ALREADY_WRITTEN");

        // 완료하고 7일이 지나면 더 쓸 수 없다
        jdbc.update("UPDATE mate_applications SET completed_at_utc = ? WHERE id = ?", utcNow().minusDays(7).minusMinutes(1), applicationId);
        assertThat(review(applicationId, mate, scores(5, 5, 5, 5, 5)).code()).isEqualTo("REVIEW_PERIOD_OVER");
        assertThat(companionOf(mate, applicationId)).containsEntry("canReview", false);
    }

    @Test
    void 한쪽만_쓴_평가는_7일_뒤_배치가_공개한다() {
        User host = join();
        User mate = join();
        int applicationId = completed(host, mate, kyotoId, null);
        review(applicationId, host, scores(5, 5, 5, 5, 5));

        reviewService.publishDue();
        assertThat(member(mate.id())).containsEntry("review_count", 0);

        jdbc.update("UPDATE mate_applications SET completed_at_utc = ? WHERE id = ?", utcNow().minusDays(7).minusMinutes(1), applicationId);
        reviewService.publishDue();
        assertThat(member(mate.id())).containsEntry("review_count", 1);
        assertThat((BigDecimal) member(mate.id()).get("adjusted_score")).isEqualByComparingTo("75");
        // 다시 돌아도 그대로다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews WHERE application_id = ? AND published_at_utc IS NULL",
                Integer.class, applicationId)).isZero();
        reviewService.publishDue();
        assertThat(member(mate.id())).containsEntry("review_count", 1);
    }

    // ---- F2 여권, F4 여행 지도 ----

    @Test
    @SuppressWarnings("unchecked")
    void 여권과_여행_지도는_완료한_동행으로_만든다() {
        User me = join();
        User friend = join();
        assertThat(get("/api/members/me/passport", me).body()).containsEntry("grade", "BEGINNER").containsEntry("totalMileage", 0)
                .containsEntry("reviewCount", 0).containsEntry("stamps", List.of());
        assertThat(get("/api/members/me/passport", me).body().get("adjustedScore")).isNull();

        int kyoto = completed(me, friend, kyotoId, null);
        int kyotoAgain = completed(friend, me, kyotoId, null);
        int seoul = completed(me, friend, null, 1);
        companion(join(), join(), kyotoId, null); // 남의 동행은 세지 않는다

        Res passport = get("/api/members/me/passport", me);
        assertThat(passport.status()).isEqualTo(200);
        assertThat(passport.body()).containsEntry("totalMileage", 300);
        assertThat((Map<String, Object>) passport.body().get("stats")).containsEntry("completedCount", 3)
                .containsEntry("cityCount", 2).containsEntry("countryCount", 2);
        List<Map<String, Object>> stamps = (List<Map<String, Object>>) passport.body().get("stamps");
        assertThat(stamps).hasSize(3);
        assertThat(stamps).filteredOn(s -> s.get("applicationId").equals(kyoto)).first()
                .satisfies(s -> assertThat(s).containsEntry("cityName", "교토").containsEntry("countryCode", "JP"));
        assertThat(stamps).filteredOn(s -> s.get("applicationId").equals(seoul)).first()
                .satisfies(s -> assertThat(s).containsEntry("cityName", "서울").containsEntry("countryCode", "KR"));
        assertThat((String) stamps.get(0).get("date")).matches("\\d{4}-\\d{2}-\\d{2}");

        Res atlas = get("/api/members/me/atlas", me);
        assertThat(atlas.body()).containsEntry("countries", List.of("JP", "KR")).containsEntry("krSidos", List.of("1"))
                .containsEntry("worldRate", 0.0103).containsEntry("krRate", 0.0588);
        List<Map<String, Object>> regions = (List<Map<String, Object>>) atlas.body().get("regions");
        assertThat(regions).extracting(r -> r.get("code")).containsExactlyInAnyOrder("JP", "KR", "KR-1");
        assertThat(regions).filteredOn(r -> r.get("code").equals("JP")).first()
                .satisfies(r -> assertThat((List<Integer>) r.get("applicationIds")).containsExactlyInAnyOrder(kyoto, kyotoAgain));
        assertThat(get("/api/members/me/atlas", null).status()).isEqualTo(401);
    }

    // ---- G3, G4 차단 해제·목록 ----

    @Test
    void 차단한_회원을_보고_차단을_푼다() {
        User me = join();
        User a = join();
        User b = join();
        call(HttpMethod.POST, "/api/members/" + a.id() + "/block", me, null);
        call(HttpMethod.POST, "/api/members/" + b.id() + "/block", me, null);

        Res list = get("/api/members/me/blocks", me);
        assertThat(list.status()).isEqualTo(200);
        assertThat(list.body()).containsEntry("total", 2);
        assertThat(list.items()).extracting(i -> i.get("memberId")).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(list.items().get(0)).containsKeys("nickname", "profileImageUrl", "blockedAt").containsEntry("withdrawn", false);
        // 남이 나를 차단한 것은 내 목록에 없다
        assertThat(get("/api/members/me/blocks", a).body()).containsEntry("total", 0);

        Res unblock = call(HttpMethod.DELETE, "/api/members/" + a.id() + "/block", me, null);
        assertThat(unblock.status()).isEqualTo(200);
        assertThat(unblock.body()).containsEntry("memberId", a.id()).containsEntry("blocked", false);
        assertThat(get("/api/members/me/blocks", me).items()).extracting(i -> i.get("memberId")).containsExactly(b.id());
        // 차단하지 않은 회원을 풀어도 성공이고, 풀고 나면 다시 차단할 수 있다
        assertThat(call(HttpMethod.DELETE, "/api/members/" + a.id() + "/block", me, null).status()).isEqualTo(200);
        assertThat(call(HttpMethod.POST, "/api/members/" + a.id() + "/block", me, null).status()).isEqualTo(200);
        assertThat(call(HttpMethod.DELETE, "/api/members/" + a.id() + "/block", null, null).status()).isEqualTo(401);
    }

    // ---- H6, H7 관리자 평가 관리 ----

    @Test
    @SuppressWarnings("unchecked")
    void 관리자가_신고된_평가를_숨기면_평점에서_빠진다() {
        User admin = admin();
        User host = join();
        User mate = join();
        int applicationId = completed(host, mate, kyotoId, null);
        int reviewId = (Integer) review(applicationId, host, scores(1, 1, 1, 1, 1)).body().get("reviewId");
        int otherReviewId = (Integer) review(applicationId, mate, scores(5, 5, 5, 5, 5)).body().get("reviewId");
        assertThat(member(mate.id())).containsEntry("review_count", 1);

        assertThat(get("/api/admin/reviews", host).status()).isEqualTo(403);
        assertThat(get("/api/admin/reviews?flagged=true", admin).items()).extracting(i -> i.get("reviewId"))
                .doesNotContain(reviewId, otherReviewId);
        Res report = call(HttpMethod.POST, "/api/reports", mate, Map.of("reportedId", host.id(), "targetType", "REVIEW",
                "reviewId", reviewId, "reason", "ABUSE", "detail", "사실과 달라요"));
        assertThat(report.status()).isEqualTo(200);

        List<Map<String, Object>> flagged = get("/api/admin/reviews?flagged=true", admin).items();
        assertThat(flagged).extracting(i -> i.get("reviewId")).contains(reviewId).doesNotContain(otherReviewId);
        Map<String, Object> item = flagged.stream().filter(i -> i.get("reviewId").equals(reviewId)).findFirst().orElseThrow();
        assertThat(item).containsEntry("score", 20).containsEntry("status", "VISIBLE").containsEntry("published", true)
                .containsEntry("reportCount", 1).containsEntry("applicationId", applicationId);
        assertThat((Map<String, Object>) item.get("reviewer")).containsEntry("memberId", host.id()).containsEntry("nickname", host.nickname());
        assertThat((Map<String, Object>) item.get("scores")).containsEntry("promise", 1).containsEntry("rejoin", 1);
        assertThat(get("/api/admin/reviews?size=50", admin).items()).extracting(i -> i.get("reviewId")).contains(reviewId, otherReviewId);

        Res hidden = call(HttpMethod.PATCH, "/api/admin/reviews/" + reviewId, admin, Map.of("status", "HIDDEN"));
        assertThat(hidden.status()).isEqualTo(200);
        assertThat(hidden.body()).containsEntry("reviewId", reviewId).containsEntry("status", "HIDDEN");
        assertThat(member(mate.id())).containsEntry("review_count", 0).containsEntry("grade", "BEGINNER");
        assertThat(member(mate.id()).get("adjusted_score")).isNull();
        assertThat(companionOf(mate, applicationId).get("receivedReview")).isNull();

        call(HttpMethod.PATCH, "/api/admin/reviews/" + reviewId, admin, Map.of("status", "VISIBLE"));
        assertThat(member(mate.id())).containsEntry("review_count", 1);
        assertThat(call(HttpMethod.PATCH, "/api/admin/reviews/999999", admin, Map.of("status", "HIDDEN")).code()).isEqualTo("REVIEW_NOT_FOUND");
        assertThat(call(HttpMethod.PATCH, "/api/admin/reviews/" + reviewId, admin, Map.of("status", "GONE")).code()).isEqualTo("INVALID_REQUEST");
        assertThat(call(HttpMethod.PATCH, "/api/admin/reviews/" + reviewId, host, Map.of("status", "HIDDEN")).status()).isEqualTo(403);
    }

    @Test
    void 같은_사람이_받은_평가가_동시에_공개돼도_둘_다_저장되고_평가_수가_맞다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                User a = join();
                User b = join();
                User c = join();
                int x = completed(a, b, kyotoId, null);
                // 같은 사람이 낀 두 동행이 겹치지 않게 x 를 하루 앞으로 옮긴다
                jdbc.update("UPDATE plan_items pi JOIN mate_application_items ai ON ai.plan_item_id = pi.id "
                        + "SET pi.start_at_utc = pi.start_at_utc - INTERVAL 1 DAY, pi.end_at_utc = pi.end_at_utc - INTERVAL 1 DAY "
                        + "WHERE ai.application_id = ?", x);
                int y = completed(c, b, kyotoId, null);
                assertThat(review(x, a, scores(5, 5, 5, 5, 5)).status()).isEqualTo(200);
                assertThat(review(y, c, scores(4, 4, 4, 4, 4)).status()).isEqualTo(200);

                // b 가 두 동행의 평가를 동시에 써서, b 가 받은 평가 두 건이 동시에 공개된다
                CountDownLatch go = new CountDownLatch(1);
                Future<Res> fx = pool.submit(() -> {
                    go.await();
                    return review(x, b, scores(5, 5, 5, 5, 5));
                });
                Future<Res> fy = pool.submit(() -> {
                    go.await();
                    return review(y, b, scores(5, 5, 5, 5, 5));
                });
                go.countDown();
                assertThat(List.of(fx.get(30, TimeUnit.SECONDS), fy.get(30, TimeUnit.SECONDS)))
                        .allSatisfy(r -> assertThat(r.status()).isEqualTo(200));
                assertThat(member(b.id())).containsEntry("review_count", 2);
            }
        } finally {
            pool.shutdown();
        }
    }

    // ---- H8, H9 관리자 마일리지 ----

    @Test
    void 관리자가_마일리지를_정정하고_이력을_본다() {
        User admin = admin();
        User host = join();
        User mate = join();
        int applicationId = completed(host, mate, kyotoId, null);

        Map<String, Object> body = new HashMap<>(Map.of("memberId", mate.id(), "applicationId", applicationId, "amount", -100,
                "reason", "중복 적립 정정"));
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", host, body).status()).isEqualTo(403);
        Res corrected = call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body);
        assertThat(corrected.status()).isEqualTo(200);
        assertThat(corrected.body()).containsEntry("memberId", mate.id()).containsEntry("totalMileage", 0).containsKey("ledgerId");
        assertThat(member(mate.id())).containsEntry("total_mileage", 0);

        // 가진 것보다 많이 뺄 수 없고, 0 이나 이유 없는 정정은 받지 않는다
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("MILEAGE_INSUFFICIENT");
        body.put("amount", 0);
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("INVALID_REQUEST");
        body.put("amount", 50);
        body.put("reason", " ");
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("INVALID_REQUEST");
        body.put("reason", "이벤트 보상");
        body.put("memberId", 999999);
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("MEMBER_NOT_FOUND");
        body.put("memberId", mate.id());
        body.put("applicationId", 999999);
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("APPLICATION_NOT_FOUND");
        // 이 회원이 끼지 않은 동행은 붙일 수 없다
        body.put("applicationId", completed(join(), join(), kyotoId, null));
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).code()).isEqualTo("INVALID_REQUEST");
        body.remove("applicationId");
        assertThat(call(HttpMethod.POST, "/api/admin/mileage/corrections", admin, body).body()).containsEntry("totalMileage", 50);

        Res mine = get("/api/members/me/mileage", mate);
        assertThat(mine.body()).containsEntry("total", 3);
        assertThat(mine.items()).extracting(i -> i.get("amount")).containsExactly(50, -100, 100);
        assertThat(mine.items().get(1)).containsEntry("eventType", "CORRECTION").containsEntry("reason", "중복 적립 정정");

        Res adminList = get("/api/admin/mileage?memberId=" + mate.id(), admin);
        assertThat(adminList.body()).containsEntry("total", 3).containsEntry("size", 20);
        assertThat(adminList.items().get(0)).containsEntry("memberId", mate.id()).containsEntry("nickname", mate.nickname())
                .containsKeys("ledgerId", "createdAt");
        assertThat(((Number) get("/api/admin/mileage", admin).body().get("total")).intValue()).isGreaterThanOrEqualTo(4);
        assertThat(get("/api/admin/mileage", host).status()).isEqualTo(403);
    }

    // ---- H10 계정 정지·해제 ----

    @Test
    void 관리자가_계정을_정지하면_로그인할_수_없고_근거_신고가_처리된다() {
        User admin = admin();
        User reporter = join();
        User target = join();
        int reportId = (Integer) call(HttpMethod.POST, "/api/reports", reporter,
                Map.of("reportedId", target.id(), "targetType", "MEMBER", "reason", "HARASSMENT")).body().get("reportId");
        String path = "/api/admin/members/" + target.id() + "/status";

        assertThat(call(HttpMethod.PATCH, path, reporter, Map.of("status", "SUSPENDED")).status()).isEqualTo(403);
        Res suspended = call(HttpMethod.PATCH, path, admin, Map.of("status", "SUSPENDED", "reportId", reportId));
        assertThat(suspended.status()).isEqualTo(200);
        assertThat(suspended.body()).containsEntry("memberId", target.id()).containsEntry("accountStatus", "SUSPENDED");
        assertThat(jdbc.queryForMap("SELECT status, handled_by FROM reports WHERE id = ?", reportId))
                .containsEntry("status", "DONE").containsEntry("handled_by", admin.id());
        Res login = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", target.email(), "password", PASSWORD));
        assertThat(login.code()).isEqualTo("ACCOUNT_SUSPENDED");
        // 정지 전에 받은 토큰도 바로 막힌다. 로그인 없이 볼 수 있는 곳은 비로그인으로 다룬다
        Res withOldToken = call(HttpMethod.GET, "/api/members/me", target, null);
        assertThat(withOldToken.status()).isEqualTo(403);
        assertThat(withOldToken.code()).isEqualTo("ACCOUNT_SUSPENDED");
        assertThat(call(HttpMethod.POST, "/api/reports", target,
                Map.of("reportedId", reporter.id(), "targetType", "MEMBER", "reason", "HARASSMENT")).code()).isEqualTo("ACCOUNT_SUSPENDED");
        assertThat(call(HttpMethod.GET, "/api/members/nickname/check?nickname=" + target.nickname() + "x", target, null).status()).isEqualTo(200);

        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "ACTIVE")).body()).containsEntry("accountStatus", "ACTIVE");
        assertThat(call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", target.email(), "password", PASSWORD)).status())
                .isEqualTo(200);

        // 다른 회원의 신고를 근거로 댈 수 없고, 관리자·탈퇴 회원·없는 회원은 바꿀 수 없다
        assertThat(call(HttpMethod.PATCH, "/api/admin/members/" + reporter.id() + "/status", admin,
                Map.of("status", "SUSPENDED", "reportId", reportId)).code()).isEqualTo("INVALID_REQUEST");
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "SUSPENDED", "reportId", 999999)).code()).isEqualTo("REPORT_NOT_FOUND");
        assertThat(member(target.id())).containsEntry("account_status", "ACTIVE");
        assertThat(call(HttpMethod.PATCH, "/api/admin/members/" + admin.id() + "/status", admin, Map.of("status", "SUSPENDED")).code())
                .isEqualTo("MEMBER_STATUS_UNCHANGEABLE");
        assertThat(call(HttpMethod.PATCH, "/api/admin/members/999999/status", admin, Map.of("status", "SUSPENDED")).code())
                .isEqualTo("MEMBER_NOT_FOUND");
        assertThat(call(HttpMethod.PATCH, path, admin, Map.of("status", "WITHDRAWN")).code()).isEqualTo("INVALID_REQUEST");
    }
}
