package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.sql.DataSource;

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

import com.ssafy.mapmates.service.CompanionService;

/**
 * 실제 서버와 MySQL(mapmates3_test) 로 받은 요청, 수락·거절, 확정 동행의 취소·완료를 확인한다 (D4~D8).
 * 모집글과 요청을 만드는 API 는 다른 담당이라, 그 데이터는 DB 에 직접 넣는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CompanionApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DataSource dataSource;
    @Autowired
    CompanionService companionService;

    RestClient client;
    int attractionNo;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items() {
            return (List<Map<String, Object>>) body.get("items");
        }
    }

    record User(int id, String token, String nickname) {
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        attractionNo = insert("INSERT INTO attractions (title, country_code) VALUES (?, 'JP')", "니시키 시장");
    }

    // ---- 도우미 ----

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, String token) {
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (token != null) spec.header("Authorization", "Bearer " + token);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    Res get(String path, User user) {
        return call(HttpMethod.GET, path, user.token());
    }

    Res post(String path, User user) {
        return call(HttpMethod.POST, path, user.token());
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
        Map<String, Object> body = Map.of("email", id + "@example.com", "password", PASSWORD, "nickname", "t" + id,
                "agreements", agreements);
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", id + "@example.com", "password", PASSWORD)).retrieve().body(Map.class);
        return new User((Integer) joined.get("memberId"), (String) login.get("token"), "t" + id);
    }

    static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }

    /** 교토 일정과 그 모집글. 모집글 ID 를 준다. */
    int post(User host) {
        int planId = insert("INSERT INTO plans (member_id, title, time_zone) VALUES (?, '교토 여행', 'Asia/Tokyo')", host.id());
        return insert("INSERT INTO mate_posts (plan_id, member_id, title, category, open_chat_url) VALUES (?, ?, ?, 'FOOD', ?)",
                planId, host.id(), "교토 니시키 시장 동행", "https://open.kakao.com/o/test");
    }

    int planOf(int postId) {
        return jdbc.queryForObject("SELECT plan_id FROM mate_posts WHERE id = ?", Integer.class, postId);
    }

    /** 모집글에 공개되고 열려 있는 일정 항목. start 부터 2시간짜리다. */
    int item(int postId, LocalDateTime startUtc) {
        return insert("INSERT INTO plan_items (plan_id, attraction_no, cost, cost_known, start_at_utc, end_at_utc, is_public, is_open) "
                + "VALUES (?, ?, 30000, 1, ?, ?, 1, 1)", planOf(postId), attractionNo, startUtc, startUtc.plusHours(2));
    }

    /** 대기 중인 요청. */
    int apply(int postId, User applicant, int... planItemIds) {
        int applicationId = insert("INSERT INTO mate_applications (post_id, member_id, message) VALUES (?, ?, '같이 가요')",
                postId, applicant.id());
        for (int planItemId : planItemIds) {
            jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", applicationId, planItemId);
        }
        return applicationId;
    }

    /** 수락까지 끝난 확정 동행. */
    int companion(User host, User mate, LocalDateTime startUtc) {
        int postId = post(host);
        int applicationId = apply(postId, mate, item(postId, startUtc));
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).status()).isEqualTo(200);
        return applicationId;
    }

    String statusOf(int applicationId) {
        return jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, applicationId);
    }

    boolean isOpen(int planItemId) {
        return jdbc.queryForObject("SELECT is_open FROM plan_items WHERE id = ?", Boolean.class, planItemId);
    }

    String postStatus(int postId) {
        return jdbc.queryForObject("SELECT status FROM mate_posts WHERE id = ?", String.class, postId);
    }

    /** 일정이 hours 시간 전에 끝난 것으로 바꾼다. */
    void endSchedule(int applicationId, long hoursAgo) {
        LocalDateTime end = utcNow().minusHours(hoursAgo);
        jdbc.update("UPDATE plan_items pi JOIN mate_application_items ai ON ai.plan_item_id = pi.id "
                + "SET pi.start_at_utc = ?, pi.end_at_utc = ? WHERE ai.application_id = ?", end.minusHours(2), end, applicationId);
    }

    // ---- D4 받은 요청 ----

    @Test
    @SuppressWarnings("unchecked")
    void 모집자는_받은_요청을_상대_정보와_함께_본다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, mate, itemId);

        Res res = get("/api/mates/applications/received?postId=" + postId, host);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("page", 1).containsEntry("size", 20).containsEntry("total", 1);
        Map<String, Object> first = res.items().get(0);
        assertThat(first).containsEntry("applicationId", applicationId).containsEntry("postId", postId)
                .containsEntry("status", "PENDING").containsEntry("postTitle", "교토 니시키 시장 동행");
        assertThat((List<Integer>) first.get("planItemIds")).containsExactly(itemId);
        // 수락할지 정할 수 있게 요청자가 남긴 말과 고른 일정(장소, 현지 시각)을 같이 준다
        assertThat(first).containsEntry("message", "같이 가요");
        List<Map<String, Object>> pickedItems = (List<Map<String, Object>>) first.get("items");
        assertThat(pickedItems).hasSize(1);
        assertThat(pickedItems.get(0)).containsEntry("planItemId", itemId).containsEntry("timeZone", "Asia/Tokyo");
        assertThat((String) pickedItems.get(0).get("placeName")).isNotBlank();
        assertThat((String) pickedItems.get(0).get("startAt")).endsWith("+09:00");
        // 모집글의 현지 시각(일본, +09:00)으로 준다
        assertThat((String) first.get("createdAt")).endsWith("+09:00");
        Map<String, Object> counterpart = (Map<String, Object>) first.get("counterpart");
        assertThat(counterpart).containsEntry("memberId", mate.id()).containsEntry("nickname", mate.nickname())
                .containsEntry("grade", "BEGINNER").containsEntry("withdrawn", false);
        assertThat((String) counterpart.get("profileImageUrl")).isNotBlank();
        assertThat(first.get("match")).isNull();
    }

    @Test
    void 받은_요청은_내_모집글에_온_것만_보이고_상태로_거를_수_있다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        apply(postId, mate, item(postId, utcNow().plusDays(10)));

        assertThat(get("/api/mates/applications/received", mate).items()).isEmpty();
        assertThat(get("/api/mates/applications/received?status=PENDING", host).items()).hasSize(1);
        assertThat(get("/api/mates/applications/received?status=ACCEPTED", host).items()).isEmpty();
        assertThat(get("/api/mates/applications/received?status=WRONG", host).status()).isEqualTo(400);
        assertThat(call(HttpMethod.GET, "/api/mates/applications/received", null).code()).isEqualTo("LOGIN_REQUIRED");
    }

    // ---- D5 수락·거절 ----

    @Test
    void 수락하면_고른_일정만_닫히고_열린_일정이_남아_있으면_모집글은_그대로다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int chosen = item(postId, utcNow().plusDays(10));
        int other = item(postId, utcNow().plusDays(11));
        int applicationId = apply(postId, mate, chosen);

        Res res = post("/api/mates/applications/" + applicationId + "/accept", host);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("applicationId", applicationId).containsEntry("status", "ACCEPTED");
        assertThat(isOpen(chosen)).isFalse();
        assertThat(isOpen(other)).isTrue();
        assertThat(postStatus(postId)).isEqualTo("OPEN");
    }

    @Test
    void 마지막_열린_일정까지_차면_모집글이_닫힌다() {
        User host = join();
        int postId = post(host);
        int applicationId = apply(postId, join(), item(postId, utcNow().plusDays(10)));

        post("/api/mates/applications/" + applicationId + "/accept", host);

        assertThat(postStatus(postId)).isEqualTo("CLOSED");
    }

    @Test
    void 거절하면_REJECTED가_되고_일정은_그대로_열려_있다() {
        User host = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, join(), itemId);

        Res res = post("/api/mates/applications/" + applicationId + "/reject", host);

        assertThat(res.body()).containsEntry("status", "REJECTED");
        assertThat(isOpen(itemId)).isTrue();
        // 끝난 요청은 활성 표시를 지워, 같은 모집글에 다시 요청할 수 있다
        assertThat(jdbc.queryForObject("SELECT is_active FROM mate_applications WHERE id = ?", Integer.class, applicationId)).isNull();
    }

    @Test
    void 내_모집글이_아니면_처리할_수_없고_이미_처리한_요청은_다시_처리할_수_없다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int applicationId = apply(postId, mate, item(postId, utcNow().plusDays(10)));

        assertThat(post("/api/mates/applications/" + applicationId + "/accept", mate).code()).isEqualTo("FORBIDDEN");
        assertThat(post("/api/mates/applications/999999999/accept", host).code()).isEqualTo("APPLICATION_NOT_FOUND");
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).status()).isEqualTo(200);

        Res again = post("/api/mates/applications/" + applicationId + "/accept", host);
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("APPLICATION_NOT_PENDING");
        assertThat(post("/api/mates/applications/" + applicationId + "/reject", host).code()).isEqualTo("APPLICATION_NOT_PENDING");
    }

    @Test
    void 닫힌_일정을_고른_요청은_수락이_거절되고_대기_상태로_남는다() {
        User host = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, join(), itemId);
        // 다른 일정이 열려 있어 모집글은 닫히지 않는다
        item(postId, utcNow().plusDays(12));
        jdbc.update("UPDATE plan_items SET is_open = 0 WHERE id = ?", itemId);

        Res res = post("/api/mates/applications/" + applicationId + "/accept", host);

        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("SLOT_FULL");
        assertThat(statusOf(applicationId)).isEqualTo("PENDING");
    }

    @Test
    void 수락하면_같은_일정을_고른_다른_대기_요청은_만료되고_다른_일정을_고른_요청은_남는다() {
        User host = join();
        int postId = post(host);
        int taken = item(postId, utcNow().plusDays(10));
        int free = item(postId, utcNow().plusDays(12));
        int accepted = apply(postId, join(), taken);
        int sameItem = apply(postId, join(), taken);
        int bothItems = apply(postId, join(), taken, free);
        int otherItem = apply(postId, join(), free);
        // 다른 모집글의 요청은 건드리지 않는다
        int otherPost = post(join());
        int elsewhere = apply(otherPost, join(), item(otherPost, utcNow().plusDays(10)));

        assertThat(post("/api/mates/applications/" + accepted + "/accept", host).status()).isEqualTo(200);

        assertThat(statusOf(accepted)).isEqualTo("ACCEPTED");
        assertThat(statusOf(sameItem)).isEqualTo("EXPIRED");
        assertThat(statusOf(bothItems)).isEqualTo("EXPIRED");
        assertThat(statusOf(otherItem)).isEqualTo("PENDING");
        assertThat(statusOf(elsewhere)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT is_active FROM mate_applications WHERE id = ?", Boolean.class, sameItem)).isNull();
        // 만료된 요청은 다시 수락할 수 없고, 같은 사람이 새로 요청할 수 있게 자리가 비워진다
        assertThat(post("/api/mates/applications/" + sameItem + "/accept", host).code()).isEqualTo("APPLICATION_NOT_PENDING");
    }

    @Test
    void 수락이_거절되면_다른_대기_요청은_만료되지_않는다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int rejected = apply(postId, mate, itemId);
        int waiting = apply(postId, join(), itemId);
        // 요청자가 같은 시간에 다른 확정 동행이 있어 수락이 SCHEDULE_CONFLICT 로 거절된다
        companion(join(), mate, utcNow().plusDays(10));

        assertThat(post("/api/mates/applications/" + rejected + "/accept", host).code()).isEqualTo("SCHEDULE_CONFLICT");

        assertThat(statusOf(rejected)).isEqualTo("PENDING");
        assertThat(statusOf(waiting)).isEqualTo("PENDING");
        assertThat(isOpen(itemId)).isTrue();
    }

    @Test
    void 이미_시작한_일정이_담긴_요청은_수락할_수_없다() {
        User host = join();
        int postId = post(host);
        int startedItemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, join(), startedItemId, item(postId, utcNow().plusDays(12)));
        jdbc.update("UPDATE plan_items SET start_at_utc = ?, end_at_utc = ? WHERE id = ?",
                utcNow().minusMinutes(10), utcNow().plusHours(2), startedItemId);

        Res res = post("/api/mates/applications/" + applicationId + "/accept", host);

        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("PLAN_ITEM_STARTED");
        assertThat(statusOf(applicationId)).isEqualTo("PENDING");
        assertThat(isOpen(startedItemId)).isTrue();
    }

    @Test
    void 요청자의_다른_확정_동행과_시간이_겹치면_수락할_수_없다() {
        User mate = join();
        LocalDateTime start = utcNow().plusDays(10);
        companion(join(), mate, start);
        User host = join();
        int postId = post(host);
        // 1시간 뒤에 시작해 앞의 2시간짜리 일정과 겹친다
        int itemId = item(postId, start.plusHours(1));
        int applicationId = apply(postId, mate, itemId);

        Res res = post("/api/mates/applications/" + applicationId + "/accept", host);

        assertThat(res.code()).isEqualTo("SCHEDULE_CONFLICT");
        assertThat(statusOf(applicationId)).isEqualTo("PENDING");
        assertThat(isOpen(itemId)).isTrue();
    }

    @Test
    void 앞_일정이_끝나는_시각에_시작하는_일정은_겹치지_않는다() {
        User mate = join();
        LocalDateTime start = utcNow().plusDays(10);
        companion(join(), mate, start);
        User host = join();
        int postId = post(host);
        int applicationId = apply(postId, mate, item(postId, start.plusHours(2)));

        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).status()).isEqualTo(200);
    }

    @Test
    void 모집글의_필수_조건과_맞지_않으면_수락할_수_없다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int applicationId = apply(postId, mate, item(postId, utcNow().plusDays(10)));

        // 성별 조건이 있는데 요청자가 성별을 입력하지 않았다
        jdbc.update("UPDATE mate_posts SET preferred_gender = 'FEMALE' WHERE id = ?", postId);
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).code()).isEqualTo("HARD_CONDITION_MISMATCH");

        // 고른 일정 비용(3만 원)이 최대 예산을 넘는다
        jdbc.update("UPDATE mate_posts SET preferred_gender = NULL, max_budget_krw = 20000 WHERE id = ?", postId);
        jdbc.update("UPDATE plans SET currency = 'KRW' WHERE id = ?", planOf(postId));
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).code()).isEqualTo("HARD_CONDITION_MISMATCH");

        jdbc.update("UPDATE mate_posts SET max_budget_krw = 30000 WHERE id = ?", postId);
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).status()).isEqualTo(200);
    }

    @Test
    void 닫힌_모집글이나_차단한_상대의_요청은_수락할_수_없다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int applicationId = apply(postId, mate, item(postId, utcNow().plusDays(10)));

        jdbc.update("UPDATE mate_posts SET status = 'CLOSED' WHERE id = ?", postId);
        assertThat(post("/api/mates/applications/" + applicationId + "/accept", host).code()).isEqualTo("POST_CLOSED");

        jdbc.update("UPDATE mate_posts SET status = 'OPEN' WHERE id = ?", postId);
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", mate.id(), host.id());
        Res blocked = post("/api/mates/applications/" + applicationId + "/accept", host);
        assertThat(blocked.status()).isEqualTo(403);
        assertThat(blocked.code()).isEqualTo("BLOCKED_RELATION");
        assertThat(statusOf(applicationId)).isEqualTo("PENDING");
    }

    @Test
    void 같은_일정에_온_요청_여럿을_동시에_수락해도_한_명만_확정된다() throws Exception {
        User host = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicants = 6;
        List<Integer> applicationIds = new ArrayList<>();
        for (int i = 0; i < applicants; i++) applicationIds.add(apply(postId, join(), itemId));

        ExecutorService pool = Executors.newFixedThreadPool(applicants);
        CountDownLatch ready = new CountDownLatch(applicants);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Res>> futures = new ArrayList<>();
        for (int applicationId : applicationIds) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return post("/api/mates/applications/" + applicationId + "/accept", host);
            }));
        }
        ready.await(10, TimeUnit.SECONDS);
        go.countDown();
        List<Res> results = new ArrayList<>();
        for (Future<Res> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() == 409).hasSize(applicants - 1)
                // 먼저 수락된 요청이 나머지를 만료시킨 뒤에 처리되므로 대기 중이 아니라는 답을 받는다
                .allSatisfy(r -> assertThat(r.code()).isEqualTo("APPLICATION_NOT_PENDING"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mate_applications WHERE post_id = ? AND status = 'ACCEPTED'",
                Integer.class, postId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mate_applications WHERE post_id = ? AND status = 'EXPIRED'",
                Integer.class, postId)).isEqualTo(applicants - 1);
    }

    @Test
    void 정원이_여럿인_일정은_동시에_수락해도_정원까지만_확정되고_취소하면_다시_열린다() throws Exception {
        User host = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        jdbc.update("UPDATE plan_items SET max_mates = 3 WHERE id = ?", itemId);
        List<Integer> applicationIds = new ArrayList<>();
        for (int i = 0; i < 6; i++) applicationIds.add(apply(postId, join(), itemId));

        ExecutorService pool = Executors.newFixedThreadPool(applicationIds.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Res>> futures = new ArrayList<>();
        for (int applicationId : applicationIds) {
            futures.add(pool.submit(() -> {
                go.await();
                return post("/api/mates/applications/" + applicationId + "/accept", host);
            }));
        }
        go.countDown();
        List<Res> results = new ArrayList<>();
        for (Future<Res> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(3);
        assertThat(isOpen(itemId)).isFalse();
        assertThat(postStatus(postId)).isEqualTo("CLOSED");
        List<Integer> accepted = jdbc.queryForList("SELECT id FROM mate_applications WHERE post_id = ? AND status = 'ACCEPTED'",
                Integer.class, postId);
        assertThat(accepted).hasSize(3);
        assertThat(post("/api/mates/companions/" + accepted.get(0) + "/cancel", host).status()).isEqualTo(200);
        assertThat(isOpen(itemId)).isTrue();
        assertThat(postStatus(postId)).isEqualTo("OPEN");
    }

    @Test
    void 수락과_취소는_모집글의_일정_행이_잠겨_있는_동안_기다린다() throws Exception {
        User host = join();
        User mate = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, mate, itemId);
        int planId = jdbc.queryForObject("SELECT plan_id FROM mate_posts WHERE id = ?", Integer.class, postId);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            // 일정 수정(B4)·모집글 수정(C4)·요청(D1)이 잡는 것과 같은 일정 행을 다른 연결에서 잡아 둔다
            Res accepted = whilePlanLocked(planId, pool,
                    () -> post("/api/mates/applications/" + applicationId + "/accept", host));
            assertThat(accepted.status()).isEqualTo(200);
            assertThat(statusOf(applicationId)).isEqualTo("ACCEPTED");

            Res canceled = whilePlanLocked(planId, pool,
                    () -> post("/api/mates/companions/" + applicationId + "/cancel", mate));
            assertThat(canceled.status()).isEqualTo(200);
            assertThat(isOpen(itemId)).isTrue();
        } finally {
            pool.shutdownNow();
        }
    }

    /** 일정 행을 잠근 채 호출을 보내, 잠금이 풀리기 전에는 끝나지 않는지 확인하고 푼 뒤의 응답을 돌려준다. */
    Res whilePlanLocked(int planId, ExecutorService pool, java.util.concurrent.Callable<Res> call) throws Exception {
        Future<Res> future;
        try (Connection lock = dataSource.getConnection()) {
            lock.setAutoCommit(false);
            try (PreparedStatement ps = lock.prepareStatement("SELECT id FROM plans WHERE id = ? FOR UPDATE")) {
                ps.setInt(1, planId);
                ps.executeQuery();
                future = pool.submit(call);
                assertThatThrownBy(() -> future.get(1500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            } finally {
                lock.rollback();
            }
        }
        return future.get(30, TimeUnit.SECONDS);
    }

    @Test
    void 한_사람이_시간이_겹치는_두_모집글에서_동시에_수락돼도_하나만_확정된다() throws Exception {
        User mate = join();
        LocalDateTime start = utcNow().plusDays(10);
        User hostA = join();
        User hostB = join();
        int postA = post(hostA);
        int postB = post(hostB);
        int applicationA = apply(postA, mate, item(postA, start));
        int applicationB = apply(postB, mate, item(postB, start.plusMinutes(30)));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        Future<Res> a = pool.submit(() -> {
            go.await();
            return post("/api/mates/applications/" + applicationA + "/accept", hostA);
        });
        Future<Res> b = pool.submit(() -> {
            go.await();
            return post("/api/mates/applications/" + applicationB + "/accept", hostB);
        });
        go.countDown();
        List<Res> results = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() == 409).hasSize(1)
                .allSatisfy(r -> assertThat(r.code()).isEqualTo("SCHEDULE_CONFLICT"));
    }

    // ---- D6 확정 동행 목록 ----

    @Test
    @SuppressWarnings("unchecked")
    void 확정_동행은_두_사람_모두에게_보이고_오픈채팅_주소와_현지_시각_일정을_준다() {
        User host = join();
        User mate = join();
        int applicationId = companion(host, mate, utcNow().plusDays(10));

        Map<String, Object> forHost = get("/api/mates/companions", host).items().get(0);
        Map<String, Object> forMate = get("/api/mates/companions?status=ACCEPTED", mate).items().get(0);

        assertThat(forHost).containsEntry("applicationId", applicationId).containsEntry("status", "ACCEPTED")
                .containsEntry("role", "HOST").containsEntry("hostDone", false).containsEntry("mateDone", false)
                .containsEntry("canComplete", false).containsEntry("blocked", false)
                .containsEntry("openChatUrl", "https://open.kakao.com/o/test");
        assertThat((Map<String, Object>) forHost.get("counterpart")).containsEntry("memberId", mate.id());
        assertThat(forMate).containsEntry("role", "MATE");
        assertThat((Map<String, Object>) forMate.get("counterpart")).containsEntry("memberId", host.id());
        Map<String, Object> item = ((List<Map<String, Object>>) forMate.get("items")).get(0);
        assertThat(item).containsEntry("placeName", "니시키 시장").containsEntry("timeZone", "Asia/Tokyo");
        assertThat((String) item.get("startAt")).endsWith("+09:00");
        assertThat(forHost.get("receivedReview")).isNull();
    }

    @Test
    void 남의_동행은_보이지_않고_상태_값이_틀리면_400이다() {
        User host = join();
        companion(host, join(), utcNow().plusDays(10));

        assertThat(get("/api/mates/companions", join()).items()).isEmpty();
        assertThat(get("/api/mates/companions?status=COMPLETED", host).items()).isEmpty();
        assertThat(get("/api/mates/companions?status=PENDING", host).status()).isEqualTo(400);
    }

    @Test
    void 차단_관계면_어느_쪽이_차단했든_blocked로만_알리고_오픈채팅_주소를_비운다() {
        User host = join();
        User mate = join();
        companion(host, mate, utcNow().plusDays(10));
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", mate.id(), host.id());

        for (User viewer : List.of(host, mate)) {
            Map<String, Object> companion = get("/api/mates/companions", viewer).items().get(0);
            assertThat(companion).containsEntry("blocked", true);
            assertThat(companion.get("openChatUrl")).isNull();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void 완료한_동행에서는_상대가_쓴_평가를_공개된_것만_본다() {
        User host = join();
        User mate = join();
        int applicationId = companion(host, mate, utcNow().plusDays(10));
        endSchedule(applicationId, 1);
        post("/api/mates/companions/" + applicationId + "/complete", host);
        post("/api/mates/companions/" + applicationId + "/complete", mate);
        int reviewId = insert("INSERT INTO reviews (application_id, reviewer_id, reviewee_id, promise_score, manner_score, comm_score, "
                + "engagement_score, again_score, score, comment) VALUES (?, ?, ?, 5, 5, 4, 4, 5, 94, '덕분에 즐거웠어요')",
                applicationId, mate.id(), host.id());

        // 공개 전
        assertThat(get("/api/mates/companions?status=COMPLETED", host).items().get(0).get("receivedReview")).isNull();

        jdbc.update("UPDATE reviews SET published_at_utc = UTC_TIMESTAMP() WHERE id = ?", reviewId);
        Map<String, Object> review = (Map<String, Object>) get("/api/mates/companions?status=COMPLETED", host).items().get(0)
                .get("receivedReview");
        assertThat(review).containsEntry("score", 94).containsEntry("comment", "덕분에 즐거웠어요");
        // 내가 받은 평가만 준다. 요청자가 쓴 평가가 요청자에게 보이지 않는다.
        assertThat(get("/api/mates/companions?status=COMPLETED", mate).items().get(0).get("receivedReview")).isNull();

        jdbc.update("UPDATE reviews SET status = 'HIDDEN' WHERE id = ?", reviewId);
        assertThat(get("/api/mates/companions?status=COMPLETED", host).items().get(0).get("receivedReview")).isNull();
    }

    // ---- D7 확정 동행 취소 ----

    @Test
    void 취소하면_일정이_다시_열리고_자동으로_닫혔던_모집글도_다시_열린다() {
        User host = join();
        User mate = join();
        int postId = post(host);
        int itemId = item(postId, utcNow().plusDays(10));
        int applicationId = apply(postId, mate, itemId);
        post("/api/mates/applications/" + applicationId + "/accept", host);
        assertThat(postStatus(postId)).isEqualTo("CLOSED");

        Res res = post("/api/mates/companions/" + applicationId + "/cancel", mate);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("status", "CANCELED");
        assertThat(isOpen(itemId)).isTrue();
        assertThat(postStatus(postId)).isEqualTo("OPEN");
        assertThat(post("/api/mates/companions/" + applicationId + "/cancel", host).code()).isEqualTo("COMPANION_NOT_ACCEPTED");
    }

    @Test
    void 모집자가_직접_닫았거나_마감이_지난_모집글은_취소해도_다시_열리지_않는다() {
        User host = join();
        int manual = post(host);
        int manualApplication = apply(manual, join(), item(manual, utcNow().plusDays(10)));
        post("/api/mates/applications/" + manualApplication + "/accept", host);
        // 모집자가 직접 닫은 글은 닫힌 이유가 비어 있다
        jdbc.update("UPDATE mate_posts SET close_reason = NULL WHERE id = ?", manual);

        int expired = post(host);
        int expiredApplication = apply(expired, join(), item(expired, utcNow().plusDays(20)));
        post("/api/mates/applications/" + expiredApplication + "/accept", host);
        jdbc.update("UPDATE mate_posts SET deadline_at_utc = ? WHERE id = ?", utcNow().minusHours(1), expired);

        post("/api/mates/companions/" + manualApplication + "/cancel", host);
        post("/api/mates/companions/" + expiredApplication + "/cancel", host);

        assertThat(postStatus(manual)).isEqualTo("CLOSED");
        assertThat(postStatus(expired)).isEqualTo("CLOSED");
    }

    @Test
    void 당사자가_아니면_취소도_완료도_할_수_없다() {
        int applicationId = companion(join(), join(), utcNow().plusDays(10));
        User outsider = join();

        assertThat(post("/api/mates/companions/" + applicationId + "/cancel", outsider).code()).isEqualTo("FORBIDDEN");
        assertThat(post("/api/mates/companions/" + applicationId + "/complete", outsider).code()).isEqualTo("FORBIDDEN");
        assertThat(statusOf(applicationId)).isEqualTo("ACCEPTED");
    }

    // ---- D8 동행 완료 ----

    @Test
    void 일정이_끝나기_전에는_완료를_누를_수_없다() {
        User host = join();
        int applicationId = companion(host, join(), utcNow().plusDays(10));

        Res res = post("/api/mates/companions/" + applicationId + "/complete", host);

        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("SCHEDULE_NOT_ENDED");
    }

    @Test
    void 두_사람이_모두_눌러야_완료되고_같은_사람이_두_번_누를_수_없다() {
        User host = join();
        User mate = join();
        int applicationId = companion(host, mate, utcNow().plusDays(10));
        endSchedule(applicationId, 1);
        assertThat(get("/api/mates/companions", host).items().get(0)).containsEntry("canComplete", true);

        Res first = post("/api/mates/companions/" + applicationId + "/complete", host);
        assertThat(first.body()).containsEntry("status", "ACCEPTED").containsEntry("hostDone", true).containsEntry("mateDone", false);
        assertThat(get("/api/mates/companions", host).items().get(0)).containsEntry("canComplete", false);
        assertThat(get("/api/mates/companions", mate).items().get(0)).containsEntry("canComplete", true);
        assertThat(post("/api/mates/companions/" + applicationId + "/complete", host).code()).isEqualTo("COMPLETE_ALREADY_PRESSED");

        Res second = post("/api/mates/companions/" + applicationId + "/complete", mate);
        assertThat(second.body()).containsEntry("status", "COMPLETED").containsEntry("hostDone", true).containsEntry("mateDone", true);
        assertThat(get("/api/mates/companions?status=COMPLETED", mate).items()).hasSize(1);
        assertThat(post("/api/mates/companions/" + applicationId + "/complete", mate).code()).isEqualTo("COMPANION_NOT_ACCEPTED");
    }

    @Test
    void 두_사람이_동시에_완료를_눌러도_완료_처리된다() throws Exception {
        User host = join();
        User mate = join();
        int applicationId = companion(host, mate, utcNow().plusDays(10));
        endSchedule(applicationId, 1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Res>> futures = new ArrayList<>();
        for (User user : List.of(host, mate)) {
            futures.add(pool.submit(() -> {
                go.await();
                return post("/api/mates/companions/" + applicationId + "/complete", user);
            }));
        }
        go.countDown();
        for (Future<Res> future : futures) assertThat(future.get(30, TimeUnit.SECONDS).status()).isEqualTo(200);
        pool.shutdown();

        assertThat(statusOf(applicationId)).isEqualTo("COMPLETED");
    }

    // ---- 완료 만료 ----

    @Test
    void 일정이_끝나고_7일이_지나도록_완료하지_않은_동행은_NOT_COMPLETED가_된다() {
        User host = join();
        User mate = join();
        int expired = companion(host, mate, utcNow().plusDays(10));
        int onePressed = companion(host, join(), utcNow().plusDays(12));
        int recent = companion(host, join(), utcNow().plusDays(14));
        endSchedule(onePressed, 1);
        post("/api/mates/companions/" + onePressed + "/complete", host);
        endSchedule(expired, 7 * 24 + 1);
        endSchedule(onePressed, 7 * 24 + 1);
        endSchedule(recent, 7 * 24 - 1);

        companionService.expireUncompleted();

        assertThat(statusOf(expired)).isEqualTo("NOT_COMPLETED");
        // 한쪽만 눌렀어도 같다
        assertThat(statusOf(onePressed)).isEqualTo("NOT_COMPLETED");
        assertThat(statusOf(recent)).isEqualTo("ACCEPTED");
        assertThat(get("/api/mates/companions?status=NOT_COMPLETED", mate).items()).hasSize(1)
                .allSatisfy(c -> assertThat(c.get("openChatUrl")).isNull());
        assertThat(post("/api/mates/companions/" + expired + "/complete", mate).code()).isEqualTo("COMPANION_NOT_ACCEPTED");
    }
}
