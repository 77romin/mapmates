package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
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

/** 실제 서버와 MySQL(mapmates3_test) 로 신고, 차단, 관리자 신고 처리를 확인한다 (G1, G2, H1, H2). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ReportBlockApiTest {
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

    int insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return keys.getKey().intValue();
    }

    String login(String email) {
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD)).retrieve().body(Map.class);
        return (String) login.get("token");
    }

    User join() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD, "nickname", "t" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        return new User((Integer) joined.get("memberId"), login(email), "t" + id, email);
    }

    /** 관리자 권한은 로그인할 때 토큰에 실리므로, 권한을 준 뒤 다시 로그인한다. */
    User admin() {
        User user = join();
        jdbc.update("UPDATE members SET role = 'ADMIN' WHERE id = ?", user.id());
        return new User(user.id(), login(user.email()), user.nickname(), user.email());
    }

    static Map<String, Object> reportBody(User reported, String targetType, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("reportedId", reported.id());
        body.put("targetType", targetType);
        body.put("reason", reason);
        return body;
    }

    Res report(User reporter, Map<String, Object> body) {
        return call(HttpMethod.POST, "/api/reports", reporter, body);
    }

    /** host 의 모집글에 writer 가 단 댓글. 댓글 ID 를 준다. */
    int comment(User host, User writer, String content) {
        int attractionNo = insert("INSERT INTO attractions (title) VALUES ('테스트 장소')");
        int planId = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", host.id());
        insert("INSERT INTO plan_items (plan_id, attraction_no) VALUES (?, ?)", planId, attractionNo);
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행 구해요', 'FOOD')",
                planId, host.id());
        return insert("INSERT INTO mate_post_comments (post_id, member_id, content) VALUES (?, ?, ?)", postId, writer.id(), content);
    }

    Map<String, Object> findReport(User admin, int reportId) {
        return call(HttpMethod.GET, "/api/admin/reports?size=50", admin, null).items().stream()
                .filter(r -> r.get("reportId").equals(reportId)).findFirst().orElseThrow();
    }

    // ---- G1 신고 ----

    @Test
    void 회원을_신고하면_접수_상태로_저장된다() {
        User reporter = join();
        User reported = join();
        Map<String, Object> body = reportBody(reported, "MEMBER", "HARASSMENT");
        body.put("detail", "  계속 연락을 해요.  ");

        Res res = report(reporter, body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("status", "RECEIVED");
        Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM reports WHERE id = ?", res.body().get("reportId"));
        assertThat(saved).containsEntry("reporter_id", reporter.id()).containsEntry("reported_id", reported.id())
                .containsEntry("target_type", "MEMBER").containsEntry("reason", "HARASSMENT")
                .containsEntry("detail", "계속 연락을 해요.").containsEntry("status", "RECEIVED");
    }

    @Test
    void 자기_자신이나_없는_회원은_신고할_수_없다() {
        User reporter = join();

        Res self = report(reporter, reportBody(reporter, "MEMBER", "OTHER"));
        assertThat(self.status()).isEqualTo(400);
        assertThat(self.code()).isEqualTo("REPORT_SELF");

        Map<String, Object> missing = reportBody(reporter, "MEMBER", "OTHER");
        missing.put("reportedId", 999_999_999);
        Res notFound = report(reporter, missing);
        assertThat(notFound.status()).isEqualTo(404);
        assertThat(notFound.code()).isEqualTo("MEMBER_NOT_FOUND");
    }

    @Test
    void 종류나_사유가_정해진_값이_아니거나_빠지면_400이다() {
        User reporter = join();
        User reported = join();

        assertThat(report(reporter, reportBody(reported, "POST", "ABUSE")).status()).isEqualTo(400);
        assertThat(report(reporter, reportBody(reported, "MEMBER", "BORING")).status()).isEqualTo(400);
        assertThat(report(reporter, Map.of("reportedId", reported.id(), "targetType", "MEMBER")).code()).isEqualTo("INVALID_REQUEST");
        Map<String, Object> tooLong = reportBody(reported, "MEMBER", "OTHER");
        tooLong.put("detail", "가".repeat(1001));
        assertThat(report(reporter, tooLong).status()).isEqualTo(400);
        assertThat(call(HttpMethod.POST, "/api/reports", null, reportBody(reported, "MEMBER", "OTHER")).code())
                .isEqualTo("LOGIN_REQUIRED");
    }

    @Test
    void 댓글_신고는_그_회원이_쓴_댓글이어야_한다() {
        User reporter = join();
        User writer = join();
        int commentId = comment(reporter, writer, "욕설이 담긴 댓글");

        Map<String, Object> noId = reportBody(writer, "COMMENT", "ABUSE");
        assertThat(report(reporter, noId).status()).isEqualTo(400);

        Map<String, Object> wrongWriter = reportBody(join(), "COMMENT", "ABUSE");
        wrongWriter.put("commentId", commentId);
        Res mismatch = report(reporter, wrongWriter);
        assertThat(mismatch.status()).isEqualTo(404);
        assertThat(mismatch.code()).isEqualTo("REPORT_TARGET_NOT_FOUND");

        Map<String, Object> ok = reportBody(writer, "COMMENT", "ABUSE");
        ok.put("commentId", commentId);
        Res res = report(reporter, ok);
        assertThat(res.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT comment_id FROM reports WHERE id = ?", Integer.class, res.body().get("reportId")))
                .isEqualTo(commentId);
    }

    @Test
    void 없는_평가나_나와_상관없는_동행을_붙여_신고할_수_없다() {
        User reporter = join();
        User reported = join();

        Map<String, Object> review = reportBody(reported, "REVIEW", "ABUSE");
        review.put("reviewId", 999_999_999);
        assertThat(report(reporter, review).code()).isEqualTo("REPORT_TARGET_NOT_FOUND");

        Map<String, Object> application = reportBody(reported, "MEMBER", "NO_SHOW");
        application.put("applicationId", 999_999_999);
        assertThat(report(reporter, application).code()).isEqualTo("REPORT_TARGET_NOT_FOUND");
    }

    @Test
    void 동행_상대를_신고할_때는_그_동행을_함께_남길_수_있다() {
        User host = join();
        User mate = join();
        int attractionNo = insert("INSERT INTO attractions (title) VALUES ('테스트 장소')");
        int planId = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", host.id());
        insert("INSERT INTO plan_items (plan_id, attraction_no) VALUES (?, ?)", planId, attractionNo);
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행', 'FOOD')", planId, host.id());
        int applicationId = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", postId, mate.id());

        Map<String, Object> body = reportBody(host, "MEMBER", "NO_SHOW");
        body.put("applicationId", applicationId);
        Res res = report(mate, body);

        assertThat(res.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT application_id FROM reports WHERE id = ?", Integer.class, res.body().get("reportId")))
                .isEqualTo(applicationId);
    }

    @Test
    void 처리되지_않은_같은_신고가_있으면_다시_신고할_수_없다() {
        User admin = admin();
        User reporter = join();
        User reported = join();
        int reportId = (Integer) report(reporter, reportBody(reported, "MEMBER", "HARASSMENT")).body().get("reportId");

        Res again = report(reporter, reportBody(reported, "MEMBER", "OTHER"));
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("REPORT_DUPLICATED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reports WHERE reported_id = ?", Integer.class, reported.id())).isEqualTo(1);

        // 다른 사람의 신고와 다른 대상(댓글)에 대한 신고는 따로 받는다
        assertThat(report(join(), reportBody(reported, "MEMBER", "HARASSMENT")).status()).isEqualTo(200);
        Map<String, Object> commentReport = reportBody(reported, "COMMENT", "HARASSMENT");
        commentReport.put("commentId", comment(join(), reported, "댓글"));
        assertThat(report(reporter, commentReport).status()).isEqualTo(200);
        assertThat(report(reporter, commentReport).code()).isEqualTo("REPORT_DUPLICATED");

        // 처리가 끝난 뒤에는 다시 신고할 수 있다
        assertThat(call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("status", "DONE")).status()).isEqualTo(200);
        assertThat(report(reporter, reportBody(reported, "MEMBER", "HARASSMENT")).status()).isEqualTo(200);
    }

    @Test
    void 같은_사람이라도_관련_동행이_다르면_따로_신고할_수_있다() {
        User host = join();
        User mate = join();
        int attractionNo = insert("INSERT INTO attractions (title) VALUES ('테스트 장소')");
        int[] applicationIds = new int[2];
        for (int i = 0; i < 2; i++) {
            int planId = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", host.id());
            insert("INSERT INTO plan_items (plan_id, attraction_no) VALUES (?, ?)", planId, attractionNo);
            int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행', 'FOOD')", planId, host.id());
            applicationIds[i] = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", postId, mate.id());
        }
        Map<String, Object> first = reportBody(host, "MEMBER", "NO_SHOW");
        first.put("applicationId", applicationIds[0]);
        Map<String, Object> second = reportBody(host, "MEMBER", "NO_SHOW");
        second.put("applicationId", applicationIds[1]);

        assertThat(report(mate, first).status()).isEqualTo(200);
        // 다른 동행에서 생긴 일은 따로 받고, 같은 동행을 다시 신고하면 막는다
        assertThat(report(mate, second).status()).isEqualTo(200);
        assertThat(report(mate, first).code()).isEqualTo("REPORT_DUPLICATED");
        // 동행을 적지 않은 신고도 따로 받는다
        assertThat(report(mate, reportBody(host, "MEMBER", "NO_SHOW")).status()).isEqualTo(200);
    }

    // ---- G2 차단 ----

    @Test
    void 차단하면_두_사람_사이의_대기_요청은_만료되고_확정_동행과_남의_요청은_남는다() {
        User me = join();
        User other = join();
        User third = join();
        int attractionNo = insert("INSERT INTO attractions (title) VALUES ('테스트 장소')");
        int myPlan = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", me.id());
        insert("INSERT INTO plan_items (plan_id, attraction_no) VALUES (?, ?)", myPlan, attractionNo);
        int myPost = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행', 'FOOD')", myPlan, me.id());
        int otherPlan = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", other.id());
        insert("INSERT INTO plan_items (plan_id, attraction_no) VALUES (?, ?)", otherPlan, attractionNo);
        int otherPost = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행', 'FOOD')", otherPlan, other.id());
        int received = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", myPost, other.id());
        int sent = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", otherPost, me.id());
        int fromThird = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", myPost, third.id());
        int thirdPlan = insert("INSERT INTO plans (member_id, title) VALUES (?, '여행')", third.id());
        int thirdPost = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, '동행', 'FOOD')", thirdPlan, third.id());
        int unrelated = insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", thirdPost, other.id());

        assertThat(call(HttpMethod.POST, "/api/members/" + other.id() + "/block", me, null).status()).isEqualTo(200);

        String status = "SELECT status FROM mate_applications WHERE id = ?";
        assertThat(jdbc.queryForObject(status, String.class, received)).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject(status, String.class, sent)).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject("SELECT is_active FROM mate_applications WHERE id = ?", Integer.class, sent)).isNull();
        assertThat(jdbc.queryForObject(status, String.class, fromThird)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject(status, String.class, unrelated)).isEqualTo("PENDING");
    }

    @Test
    void 차단하면_저장되고_같은_회원을_또_차단하면_409다() {
        User me = join();
        User other = join();

        Res res = call(HttpMethod.POST, "/api/members/" + other.id() + "/block", me, null);

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("memberId", other.id()).containsEntry("blocked", true);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_blocks WHERE blocker_id = ? AND blocked_id = ?", Integer.class,
                me.id(), other.id())).isEqualTo(1);

        Res again = call(HttpMethod.POST, "/api/members/" + other.id() + "/block", me, null);
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("ALREADY_BLOCKED");
        // 상대가 나를 차단하는 것은 별개다
        assertThat(call(HttpMethod.POST, "/api/members/" + me.id() + "/block", other, null).status()).isEqualTo(200);
    }

    @Test
    void 자기_자신이나_없는_회원은_차단할_수_없다() {
        User me = join();

        Res self = call(HttpMethod.POST, "/api/members/" + me.id() + "/block", me, null);
        assertThat(self.status()).isEqualTo(400);
        assertThat(self.code()).isEqualTo("BLOCK_SELF");
        assertThat(call(HttpMethod.POST, "/api/members/999999999/block", me, null).code()).isEqualTo("MEMBER_NOT_FOUND");
        assertThat(call(HttpMethod.POST, "/api/members/" + me.id() + "/block", null, null).code()).isEqualTo("LOGIN_REQUIRED");
    }

    // ---- H1 관리자 신고 목록 ----

    @Test
    void 관리자가_아니면_신고_목록을_볼_수_없다() {
        User member = join();

        assertThat(call(HttpMethod.GET, "/api/admin/reports", member, null).code()).isEqualTo("FORBIDDEN");
        assertThat(call(HttpMethod.GET, "/api/admin/reports", null, null).code()).isEqualTo("LOGIN_REQUIRED");
        assertThat(call(HttpMethod.PATCH, "/api/admin/reports/1", member, Map.of("status", "DONE")).code()).isEqualTo("FORBIDDEN");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 관리자는_신고와_대상_요약_누적_신고_수_댓글_내용을_본다() {
        User admin = admin();
        User reporter = join();
        User writer = join();
        int commentId = comment(reporter, writer, "욕설이 담긴 댓글");
        report(join(), reportBody(writer, "MEMBER", "FAKE_PROFILE"));
        Map<String, Object> body = reportBody(writer, "COMMENT", "ABUSE");
        body.put("commentId", commentId);
        body.put("detail", "욕설이 있어요.");
        int reportId = (Integer) report(reporter, body).body().get("reportId");

        Res list = call(HttpMethod.GET, "/api/admin/reports?status=RECEIVED&size=50", admin, null);

        assertThat(list.status()).isEqualTo(200);
        assertThat(list.body()).containsEntry("page", 1).containsEntry("size", 50);
        Map<String, Object> found = findReport(admin, reportId);
        assertThat(found).containsEntry("targetType", "COMMENT").containsEntry("reason", "ABUSE")
                .containsEntry("detail", "욕설이 있어요.").containsEntry("status", "RECEIVED")
                .containsEntry("commentId", commentId).containsEntry("commentContent", "욕설이 담긴 댓글");
        assertThat((String) found.get("createdAt")).endsWith("+09:00");
        assertThat(found.get("memo")).isNull();
        assertThat((Map<String, Object>) found.get("reporter")).containsEntry("memberId", reporter.id())
                .containsEntry("nickname", reporter.nickname());
        assertThat((Map<String, Object>) found.get("reported")).containsEntry("memberId", writer.id())
                .containsEntry("nickname", writer.nickname()).containsEntry("accountStatus", "ACTIVE")
                .containsEntry("reportCount", 2);
    }

    @Test
    void 신고_목록은_최근_것부터_주고_상태로_거른다() {
        User admin = admin();
        User reporter = join();
        int first = (Integer) report(reporter, reportBody(join(), "MEMBER", "OTHER")).body().get("reportId");
        int second = (Integer) report(reporter, reportBody(join(), "MEMBER", "OTHER")).body().get("reportId");
        call(HttpMethod.PATCH, "/api/admin/reports/" + first, admin, Map.of("status", "DONE"));

        List<Object> received = call(HttpMethod.GET, "/api/admin/reports?status=RECEIVED&size=50", admin, null).items().stream()
                .map(r -> r.get("reportId")).toList();
        List<Object> done = call(HttpMethod.GET, "/api/admin/reports?status=DONE&size=50", admin, null).items().stream()
                .map(r -> r.get("reportId")).toList();
        List<Object> all = call(HttpMethod.GET, "/api/admin/reports?size=50", admin, null).items().stream()
                .map(r -> r.get("reportId")).toList();

        assertThat(received).contains(second).doesNotContain(first);
        assertThat(done).contains(first).doesNotContain(second);
        assertThat(all.indexOf(second)).isLessThan(all.indexOf(first));
        assertThat(call(HttpMethod.GET, "/api/admin/reports?status=WRONG", admin, null).status()).isEqualTo(400);
    }

    // ---- H2 신고 처리 ----

    @Test
    void 처리하면_처리한_관리자와_메모가_남는다() {
        User admin = admin();
        int reportId = (Integer) report(join(), reportBody(join(), "MEMBER", "OTHER")).body().get("reportId");

        Res res = call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("status", "DONE", "memo", "경고 조치함"));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("reportId", reportId).containsEntry("status", "DONE").containsEntry("memo", "경고 조치함");
        Map<String, Object> found = findReport(admin, reportId);
        assertThat(found).containsEntry("status", "DONE").containsEntry("memo", "경고 조치함").containsEntry("handledBy", admin.id());
        assertThat((String) found.get("handledAt")).endsWith("+09:00");
    }

    @Test
    void 메모_없이_상태만_바꾸면_메모는_그대로이고_접수로_되돌리면_처리자가_비워진다() {
        User admin = admin();
        int reportId = (Integer) report(join(), reportBody(join(), "MEMBER", "OTHER")).body().get("reportId");
        call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("status", "DONE", "memo", "확인 중"));

        Res back = call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("status", "RECEIVED"));

        assertThat(back.body()).containsEntry("status", "RECEIVED").containsEntry("memo", "확인 중");
        Map<String, Object> found = findReport(admin, reportId);
        assertThat(found.get("handledBy")).isNull();
        assertThat(found.get("handledAt")).isNull();
    }

    @Test
    void 없는_신고나_잘못된_값은_처리할_수_없다() {
        User admin = admin();
        int reportId = (Integer) report(join(), reportBody(join(), "MEMBER", "OTHER")).body().get("reportId");

        Res missing = call(HttpMethod.PATCH, "/api/admin/reports/999999999", admin, Map.of("status", "DONE"));
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.code()).isEqualTo("REPORT_NOT_FOUND");
        assertThat(call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("status", "CLOSED")).status()).isEqualTo(400);
        assertThat(call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin, Map.of("memo", "상태 없음")).status()).isEqualTo(400);
        assertThat(call(HttpMethod.PATCH, "/api/admin/reports/" + reportId, admin,
                Map.of("status", "DONE", "memo", "가".repeat(501))).status()).isEqualTo(400);
    }
}
