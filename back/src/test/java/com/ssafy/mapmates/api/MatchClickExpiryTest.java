package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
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
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.service.ApplicationExpiryJob;

/** 추천 클릭 기록(E4)과 대기 요청 만료 배치(D30). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MatchClickExpiryTest {
    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ApplicationExpiryJob expiryJob;

    record User(int id, String token) {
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
        RestClient client = RestClient.create("http://localhost:" + port);
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", id + "@example.com", "password", "Trip2026!", "nickname", "c" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", id + "@example.com", "password", "Trip2026!")).retrieve().body(Map.class);
        return new User((Integer) joined.get("memberId"), (String) login.get("token"));
    }

    int click(User user, int resultId) {
        RestClient client = RestClient.create("http://localhost:" + port);
        return client.method(HttpMethod.POST).uri("/api/match/results/" + resultId + "/click")
                .header("Authorization", "Bearer " + user.token())
                .exchange((req, res) -> res.getStatusCode().value());
    }

    /** host 의 모집글 하나와 일정 하나. 일정 시작 시각(UTC)을 받는다. [postId, itemId] */
    int[] post(User host, String startUtc) {
        int attraction = insert("INSERT INTO attractions (title) VALUES ('장소')");
        int planId = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", host.id());
        int itemId = insert("INSERT INTO plan_items (plan_id, attraction_no, start_at_utc, end_at_utc, is_public, is_open) "
                + "VALUES (?, ?, ?, DATE_ADD(?, INTERVAL 1 HOUR), 1, 1)", planId, attraction, startUtc, startUtc);
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '글', 'CITY')", planId, host.id());
        return new int[] {postId, itemId};
    }

    @Test
    void 내_추천_결과만_클릭으로_남긴다() {
        User me = join();
        int[] post = post(join(), "2099-01-01 01:00:00");
        int runId = insert("INSERT INTO match_runs (member_id) VALUES (?)", me.id());
        int resultId = insert("INSERT INTO match_results (run_id, post_id, rank_no) VALUES (?, ?, 1)", runId, post[0]);

        assertThat(click(join(), resultId)).isEqualTo(403);
        assertThat(click(me, resultId)).isEqualTo(200);
        assertThat(click(me, resultId)).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT clicked FROM match_results WHERE id = ?", Boolean.class, resultId)).isTrue();
        assertThat(click(me, 999_999_999)).isEqualTo(404);
    }

    @Test
    void 고른_일정이_시작한_대기_요청만_만료한다() {
        User host = join();
        int[] started = post(host, "2020-01-01 01:00:00");
        int[] later = post(host, "2099-01-01 01:00:00");
        int oldApp = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", started[0], join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", oldApp, started[1]);
        int newApp = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", later[0], join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", newApp, later[1]);

        expiryJob.run();
        expiryJob.run();

        assertThat(jdbc.queryForMap("SELECT status, is_active FROM mate_applications WHERE id = ?", oldApp))
                .containsEntry("status", "EXPIRED").containsEntry("is_active", null);
        assertThat(jdbc.queryForObject("SELECT status FROM mate_applications WHERE id = ?", String.class, newApp))
                .isEqualTo("PENDING");
    }
}
