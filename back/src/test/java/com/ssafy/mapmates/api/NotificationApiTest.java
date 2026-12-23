package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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

/** 실제 서버와 MySQL(mapmates3_test) 로 종 아이콘 알림(내 글 댓글, 내 댓글 답글, 받은 요청, 요청 결과)을 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NotificationApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    RestClient client;

    record Res(int status, Map<String, Object> body) {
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

    static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }

    int post(User host, String title) {
        int planId = insert("INSERT INTO plans (member_id, title, time_zone, area_code) VALUES (?, '여행', 'Asia/Seoul', 6)", host.id());
        return insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, ?, 'FOOD')", planId, host.id(), title);
    }

    int comment(int postId, User writer, Integer parentId, String content, LocalDateTime at) {
        return insert("INSERT INTO mate_post_comments (post_id, member_id, parent_id, content, created_at_utc) VALUES (?, ?, ?, ?, ?)",
                postId, writer.id(), parentId, content, at);
    }

    List<Map<String, Object>> notifications(User user) {
        Res res = get("/api/members/me/notifications", user);
        assertThat(res.status()).isEqualTo(200);
        return res.items();
    }

    @Test
    void 내_글의_댓글과_내_댓글의_답글과_받은_요청을_새것부터_준다() {
        User host = join();
        User mate = join();
        User other = join();
        LocalDateTime now = utcNow();
        int myPost = post(host, "부산 맛집 같이 가요");
        int othersPost = post(other, "강릉 바다 보러 가요");

        int c1 = comment(myPost, mate, null, "몇 시에 만나요?", now.minusMinutes(30));
        int answer = comment(myPost, host, c1, "오전 10시요", now.minusMinutes(29)); // 내가 쓴 답글은 나에게 알림이 아니다
        int mine = comment(othersPost, host, null, "저도 갈래요", now.minusMinutes(20));
        comment(othersPost, other, mine, "좋아요!", now.minusMinutes(10));
        int app = insert("INSERT INTO mate_applications (post_id, member_id, message, created_at_utc) VALUES (?, ?, ?, ?)",
                myPost, mate.id(), "같이 가고 싶어요", now.minusMinutes(5));

        List<Map<String, Object>> items = notifications(host);
        assertThat(items).extracting(i -> i.get("type")).containsExactly("REQUEST", "REPLY", "COMMENT");
        assertThat(items.get(0)).containsEntry("id", "a" + app + "-REQUEST").containsEntry("postId", myPost)
                .containsEntry("actorNickname", mate.nickname()).containsEntry("preview", "같이 가고 싶어요");
        assertThat(items.get(1)).containsEntry("postId", othersPost).containsEntry("postTitle", "강릉 바다 보러 가요")
                .containsEntry("actorNickname", other.nickname());
        assertThat(items.get(2)).containsEntry("id", "c" + c1).containsEntry("preview", "몇 시에 만나요?");
        assertThat((String) items.get(2).get("createdAt")).endsWith("Z");

        // 댓글 쓴 사람은 모집자의 답글을 받는다
        assertThat(notifications(mate)).extracting(i -> i.get("id")).containsExactly("c" + answer);
    }

    @Test
    void 보낸_요청의_수락_거절을_알리고_오래된_것과_차단한_회원은_뺀다() {
        User host = join();
        User mate = join();
        LocalDateTime now = utcNow();
        int accepted = insert("INSERT INTO mate_applications (post_id, member_id, status, is_active, decided_at_utc) "
                + "VALUES (?, ?, 'ACCEPTED', 1, ?)", post(host, "수락된 글"), mate.id(), now.minusMinutes(3));
        int rejected = insert("INSERT INTO mate_applications (post_id, member_id, status, is_active, decided_at_utc) "
                + "VALUES (?, ?, 'REJECTED', NULL, ?)", post(host, "거절된 글"), mate.id(), now.minusMinutes(1));
        insert("INSERT INTO mate_applications (post_id, member_id, status, is_active, decided_at_utc) "
                + "VALUES (?, ?, 'ACCEPTED', 1, ?)", post(host, "오래된 글"), mate.id(), now.minusDays(20));

        List<Map<String, Object>> items = notifications(mate);
        assertThat(items).extracting(i -> i.get("id")).containsExactly("a" + rejected + "-REJECTED", "a" + accepted + "-ACCEPTED");
        assertThat(items.get(0)).containsEntry("actorNickname", host.nickname()).containsEntry("postTitle", "거절된 글");

        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", mate.id(), host.id());
        assertThat(notifications(mate)).isEmpty();
    }

    @Test
    void 로그인하지_않으면_401() {
        assertThat(get("/api/members/me/notifications", null).status()).isEqualTo(401);
    }
}
