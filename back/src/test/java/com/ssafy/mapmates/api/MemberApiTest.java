package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/** 실제 서버와 MySQL(mapmates3_test) 로 회원·인증 API 를 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MemberApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    RestClient client;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
    }

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, String token, Object body) {
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (token != null) spec.header("Authorization", "Bearer " + token);
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    /** 닉네임은 12자 제한이라 짧은 무작위 값으로 만든다. */
    static String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    static List<Map<String, Object>> agreements(boolean terms) {
        return List.of(Map.of("code", "TERMS", "agreed", terms), Map.of("code", "PRIVACY", "agreed", true),
                Map.of("code", "AGE14", "agreed", true), Map.of("code", "MARKETING", "agreed", false));
    }

    static Map<String, Object> joinBody(String id) {
        return Map.of("email", id + "@example.com", "password", PASSWORD, "nickname", "t" + id, "agreements", agreements(true));
    }

    /** 가입하고 로그인해 { token, memberId } 를 준다. */
    Map<String, Object> joinAndLogin(String id) {
        Res join = call(HttpMethod.POST, "/api/auth/join", null, joinBody(id));
        assertThat(join.status()).isEqualTo(200);
        Res login = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", id + "@example.com", "password", PASSWORD));
        assertThat(login.status()).isEqualTo(200);
        return Map.of("token", login.body().get("token"), "memberId", join.body().get("memberId"));
    }

    @Test
    void 가입하면_약관이_저장되고_로그인해_내_정보를_본다() {
        String id = unique();
        Res join = call(HttpMethod.POST, "/api/auth/join", null, joinBody(id));
        assertThat(join.status()).isEqualTo(200);
        assertThat(join.body()).containsEntry("nickname", "t" + id);
        int memberId = (Integer) join.body().get("memberId");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_agreements WHERE member_id = ?", Integer.class, memberId))
                .isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM members WHERE id = ?", String.class, memberId))
                .doesNotContain(PASSWORD);

        // 이메일은 대소문자를 가리지 않는다
        Res login = call(HttpMethod.POST, "/api/auth/login", null,
                Map.of("email", id.toUpperCase() + "@Example.com", "password", PASSWORD));
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.body()).containsEntry("needsProfile", false).containsEntry("needsTravelProfile", true);
        assertThat((Map<String, Object>) login.body().get("member"))
                .containsEntry("id", memberId).containsEntry("role", "USER")
                .containsEntry("profileImageUrl", "/images/profile/default.png");

        Res me = call(HttpMethod.GET, "/api/members/me", (String) login.body().get("token"), null);
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.body()).containsEntry("email", id + "@example.com").containsEntry("hasPassword", true)
                .containsEntry("grade", "BEGINNER").containsEntry("totalMileage", 0);
        assertThat(me.body().get("travelProfile")).isNull();
        assertThat(me.body()).doesNotContainKeys("passwordHash", "password");
    }

    @Test
    void 가입_형식이_틀리면_400이고_필수_약관이_빠지면_전용_코드를_준다() {
        String id = unique();
        Map<String, Object> weak = new java.util.HashMap<>(joinBody(id));
        weak.put("password", "onlyletters");
        assertThat(call(HttpMethod.POST, "/api/auth/join", null, weak).code()).isEqualTo("INVALID_REQUEST");

        Map<String, Object> badNick = new java.util.HashMap<>(joinBody(id));
        badNick.put("nickname", "a b");
        assertThat(call(HttpMethod.POST, "/api/auth/join", null, badNick).status()).isEqualTo(400);

        Map<String, Object> noTerms = new java.util.HashMap<>(joinBody(id));
        noTerms.put("agreements", agreements(false));
        Res res = call(HttpMethod.POST, "/api/auth/join", null, noTerms);
        assertThat(res.status()).isEqualTo(400);
        assertThat(res.code()).isEqualTo("REQUIRED_AGREEMENT_MISSING");

        Map<String, Object> missing = new java.util.HashMap<>(joinBody(id));
        missing.put("agreements", List.of(Map.of("code", "TERMS", "agreed", true)));
        assertThat(call(HttpMethod.POST, "/api/auth/join", null, missing).code()).isEqualTo("REQUIRED_AGREEMENT_MISSING");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM members WHERE email = ?", Integer.class, id + "@example.com"))
                .isZero();
    }

    @Test
    void 이메일과_닉네임은_겹칠_수_없다() {
        String id = unique();
        joinAndLogin(id);

        Map<String, Object> sameEmail = new java.util.HashMap<>(joinBody(id));
        sameEmail.put("nickname", "u" + unique());
        Res r1 = call(HttpMethod.POST, "/api/auth/join", null, sameEmail);
        assertThat(r1.status()).isEqualTo(409);
        assertThat(r1.code()).isEqualTo("EMAIL_DUPLICATED");

        Map<String, Object> sameNick = new java.util.HashMap<>(joinBody(unique()));
        sameNick.put("nickname", "t" + id);
        assertThat(call(HttpMethod.POST, "/api/auth/join", null, sameNick).code()).isEqualTo("NICKNAME_DUPLICATED");

        assertThat(call(HttpMethod.POST, "/api/auth/email/check", null, Map.of("email", id + "@example.com")).body())
                .containsEntry("available", false);
        assertThat(call(HttpMethod.POST, "/api/auth/email/check", null, Map.of("email", unique() + "@example.com")).body())
                .containsEntry("available", true);
        assertThat(call(HttpMethod.POST, "/api/auth/email/check", null, Map.of("email", "not-an-email")).status()).isEqualTo(400);

        assertThat(call(HttpMethod.GET, "/api/members/nickname/check?nickname=t" + id, null, null).body())
                .containsEntry("available", false);
        assertThat(call(HttpMethod.GET, "/api/members/nickname/check?nickname=x", null, null).status()).isEqualTo(400);
    }

    @Test
    void 비밀번호가_틀리거나_없는_이메일이면_같은_401을_준다() {
        String id = unique();
        joinAndLogin(id);
        Res wrong = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", id + "@example.com", "password", "Wrong2026!"));
        Res unknown = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", unique() + "@example.com", "password", PASSWORD));
        assertThat(wrong.status()).isEqualTo(401);
        assertThat(wrong.body()).isEqualTo(unknown.body());
        assertThat(wrong.code()).isEqualTo("LOGIN_FAILED");
    }

    @Test
    void 정지된_계정은_로그인할_수_없다() {
        String id = unique();
        Map<String, Object> user = joinAndLogin(id);
        jdbc.update("UPDATE members SET account_status = 'SUSPENDED' WHERE id = ?", user.get("memberId"));
        Res res = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", id + "@example.com", "password", PASSWORD));
        assertThat(res.status()).isEqualTo(403);
        assertThat(res.code()).isEqualTo("ACCOUNT_SUSPENDED");
    }

    @Test
    void 토큰이_없거나_틀리면_401이다() {
        assertThat(call(HttpMethod.GET, "/api/members/me", null, null).code()).isEqualTo("LOGIN_REQUIRED");
        assertThat(call(HttpMethod.GET, "/api/members/me", "abc.def.ghi", null).status()).isEqualTo(401);
        assertThat(call(HttpMethod.POST, "/api/auth/logout", null, null).status()).isEqualTo(401);
        assertThat(call(HttpMethod.GET, "/api/members/1/profile", null, null).status()).isEqualTo(401);
    }

    @Test
    void 닉네임과_자기소개를_고친다() {
        String id = unique();
        String other = unique();
        String token = (String) joinAndLogin(id).get("token");
        joinAndLogin(other);

        Res ok = call(HttpMethod.PUT, "/api/members/me", token, Map.of("nickname", "n" + id, "aboutMe", "천천히 걷는 여행"));
        assertThat(ok.status()).isEqualTo(200);
        assertThat(ok.body()).containsEntry("nickname", "n" + id).containsEntry("aboutMe", "천천히 걷는 여행");

        // 내 닉네임 그대로 저장하는 것은 겹침이 아니다
        assertThat(call(HttpMethod.PUT, "/api/members/me", token, Map.of("nickname", "n" + id)).status()).isEqualTo(200);
        assertThat(call(HttpMethod.GET, "/api/members/nickname/check?nickname=n" + id, token, null).body())
                .containsEntry("available", true);

        Res dup = call(HttpMethod.PUT, "/api/members/me", token, Map.of("nickname", "t" + other));
        assertThat(dup.status()).isEqualTo(409);
        assertThat(dup.code()).isEqualTo("NICKNAME_DUPLICATED");

        assertThat(call(HttpMethod.PUT, "/api/members/me", token, Map.of("nickname", "n" + id, "aboutMe", "가".repeat(301))).status())
                .isEqualTo(400);
    }

    @Test
    void 여행_성향을_저장하면_공개_프로필에_보이고_개인정보는_빠진다() {
        String id = unique();
        Map<String, Object> me = joinAndLogin(id);
        String token = (String) me.get("token");
        String viewer = (String) joinAndLogin(unique()).get("token");

        Res saved = call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("gender", "FEMALE", "birthYear", 1999,
                "pace", 3, "interests", List.of("PHOTOGRAPHY", "FOOD"), "preferredStartTime", "09:00", "smoking", false));
        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.body()).containsEntry("pace", 3).containsEntry("gender", "FEMALE");
        assertThat((List<String>) saved.body().get("interests")).containsExactlyInAnyOrder("PHOTOGRAPHY", "FOOD");
        assertThat((String) saved.body().get("preferredStartTime")).startsWith("09:00");

        assertThat(call(HttpMethod.GET, "/api/members/me", token, null).body()).containsEntry("needsTravelProfile", false);

        Res profile = call(HttpMethod.GET, "/api/members/" + me.get("memberId") + "/profile", viewer, null);
        assertThat(profile.status()).isEqualTo(200);
        assertThat(profile.body()).containsEntry("nickname", "t" + id).containsEntry("pace", 3)
                .containsEntry("smoking", false).containsEntry("completedCount", 0).containsEntry("reviewCount", 0);
        assertThat(profile.body().get("adjustedScore")).isNull();
        assertThat(profile.body()).doesNotContainKeys("email", "gender", "birthYear");

        // 성별은 말하지 않아도 된다
        Res noGender = call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("pace", 1, "interests", List.of()));
        assertThat(noGender.status()).isEqualTo(200);
        assertThat(noGender.body().get("gender")).isNull();
    }

    @Test
    void 여행_성향은_정해진_값만_받는다() {
        String token = (String) joinAndLogin(unique()).get("token");
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("pace", 6, "interests", List.of())).status())
                .isEqualTo(400);
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("pace", 3, "interests", List.of("SLEEPING"))).status())
                .isEqualTo(400);
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("pace", 3, "interests", List.of(), "gender", "X")).status())
                .isEqualTo(400);
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("pace", 3, "interests", List.of(), "birthYear", 2999)).status())
                .isEqualTo(400);
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, Map.of("interests", List.of())).status()).isEqualTo(400);
    }

    @Test
    void 평가가_5건이_되어야_평점을_공개한다() {
        Map<String, Object> me = joinAndLogin(unique());
        String token = (String) me.get("token");
        String path = "/api/members/" + me.get("memberId") + "/profile";

        jdbc.update("UPDATE members SET review_count = 4, adjusted_score = 82.5 WHERE id = ?", me.get("memberId"));
        assertThat(call(HttpMethod.GET, path, token, null).body().get("adjustedScore")).isNull();

        jdbc.update("UPDATE members SET review_count = 5 WHERE id = ?", me.get("memberId"));
        assertThat(((Number) call(HttpMethod.GET, path, token, null).body().get("adjustedScore")).doubleValue()).isEqualTo(82.5);
    }

    @Test
    void 탈퇴하면_개인정보를_비우고_같은_이메일로_다시_가입할_수_있다() {
        String id = unique();
        Map<String, Object> me = joinAndLogin(id);
        String token = (String) me.get("token");
        String viewer = (String) joinAndLogin(unique()).get("token");

        Res wrong = call(HttpMethod.DELETE, "/api/members/me", token, Map.of("confirmText", "네"));
        assertThat(wrong.status()).isEqualTo(400);
        assertThat(call(HttpMethod.DELETE, "/api/members/me", token, null).status()).isEqualTo(400);

        assertThat(call(HttpMethod.DELETE, "/api/members/me", token, Map.of("confirmText", "탈퇴")).status()).isEqualTo(200);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT account_status, email, password_hash, nickname, withdrawn_at_utc FROM members WHERE id = ?", me.get("memberId"));
        assertThat(row).containsEntry("account_status", "WITHDRAWN");
        assertThat(row.get("email")).isNull();
        assertThat(row.get("password_hash")).isNull();
        assertThat(row.get("nickname")).isNull();
        assertThat(row.get("withdrawn_at_utc")).isNotNull();

        // 남아 있는 토큰으로는 아무것도 못 한다
        assertThat(call(HttpMethod.GET, "/api/members/me", token, null).status()).isEqualTo(404);
        assertThat(call(HttpMethod.GET, "/api/members/" + me.get("memberId") + "/profile", viewer, null).code())
                .isEqualTo("MEMBER_NOT_FOUND");
        assertThat(call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", id + "@example.com", "password", PASSWORD)).status())
                .isEqualTo(401);

        assertThat(call(HttpMethod.POST, "/api/auth/join", null, joinBody(id)).status()).isEqualTo(200);
    }

    @Test
    void 진행_중인_동행이_있으면_탈퇴를_막고_남은_수를_알려_준다() {
        Map<String, Object> host = joinAndLogin(unique());
        Map<String, Object> mate = joinAndLogin(unique());
        Map<String, Object> mate2 = joinAndLogin(unique());
        Object hostId = host.get("memberId");

        jdbc.update("INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (1, '서울')");
        jdbc.update("INSERT INTO plans (member_id, title) VALUES (?, '테스트 일정')", hostId);
        Integer planId = jdbc.queryForObject("SELECT MAX(id) FROM plans WHERE member_id = ?", Integer.class, hostId);
        jdbc.update("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '테스트 모집', 'CITY')", planId, hostId);
        Integer postId = jdbc.queryForObject("SELECT id FROM mate_posts WHERE plan_id = ?", Integer.class, planId);
        jdbc.update("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", postId, mate.get("memberId"));
        jdbc.update("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'PENDING')", postId, mate2.get("memberId"));

        // 모집자와 요청자 모두 막힌다
        Res hostRes = call(HttpMethod.DELETE, "/api/members/me", (String) host.get("token"), Map.of("confirmText", "탈퇴"));
        assertThat(hostRes.status()).isEqualTo(409);
        assertThat(hostRes.body()).containsEntry("code", "WITHDRAW_BLOCKED").containsEntry("acceptedCount", 1)
                .containsEntry("pendingCount", 1);
        Res mateRes = call(HttpMethod.DELETE, "/api/members/me", (String) mate.get("token"), Map.of("confirmText", "탈퇴"));
        assertThat(mateRes.body()).containsEntry("acceptedCount", 1).containsEntry("pendingCount", 0);
        assertThat(jdbc.queryForObject("SELECT account_status FROM members WHERE id = ?", String.class, hostId)).isEqualTo("ACTIVE");

        // 정리되면 탈퇴할 수 있고, 모집 중인 글은 닫힌다
        jdbc.update("UPDATE mate_applications SET status = 'CANCELED', is_active = NULL WHERE post_id = ?", postId);
        assertThat(call(HttpMethod.DELETE, "/api/members/me", (String) host.get("token"), Map.of("confirmText", "탈퇴")).status())
                .isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT status FROM mate_posts WHERE id = ?", String.class, postId)).isEqualTo("CLOSED");
    }

    @Test
    void 없는_경로와_깨진_본문은_code가_있는_에러로_답한다() {
        Res notFound = call(HttpMethod.GET, "/api/nothing-here", null, null);
        assertThat(notFound.status()).isEqualTo(404);
        assertThat(notFound.code()).isEqualTo("NOT_FOUND");

        Res broken = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).body("{not json")
                .exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
        assertThat(broken.status()).isEqualTo(400);
        assertThat(broken.body()).containsOnlyKeys("code", "message");
    }
}
