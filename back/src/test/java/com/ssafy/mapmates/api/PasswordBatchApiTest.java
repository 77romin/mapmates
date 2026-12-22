package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.mail.MailSender;

/** 비밀번호 변경·찾기 (A13~A15) 와 관리자 배치 관리 (H3~H5). 메일은 가짜로 받아 본다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(PasswordBatchApiTest.FakeMail.class)
class PasswordBatchApiTest {
    private static final String PASSWORD = "Trip2026!";
    private static final String NEW_PASSWORD = "Seoul2027?";

    record Mail(String to, String subject, String text) {
    }

    static final List<Mail> MAILS = new ArrayList<>();

    @TestConfiguration
    static class FakeMail {
        @Bean
        @Primary
        MailSender fakeMailSender() {
            return (to, subject, text) -> {
                synchronized (MAILS) {
                    MAILS.add(new Mail(to, subject, text));
                }
            };
        }
    }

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

    record User(int id, String email, String token) {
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
        return spec.exchange((req, res) -> {
            Object b = res.bodyTo(Object.class);
            return new Res(res.getStatusCode().value(), b instanceof Map ? (Map<String, Object>) b : Map.of("list", b == null ? List.of() : b));
        });
    }

    User join() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true));
        Res joined = call(HttpMethod.POST, "/api/auth/join", null,
                Map.of("email", email, "password", PASSWORD, "nickname", "p" + id, "agreements", agreements));
        return new User((Integer) joined.body().get("memberId"), email, login(email, PASSWORD).token());
    }

    Res loginRes(String email, String password) {
        return call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", email, "password", password));
    }

    User login(String email, String password) {
        Res r = loginRes(email, password);
        assertThat(r.status()).isEqualTo(200);
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) r.body().get("member");
        return new User((Integer) m.get("id"), email, (String) r.body().get("token"));
    }

    List<Mail> mailsTo(String email) {
        synchronized (MAILS) {
            return MAILS.stream().filter(m -> m.to().equals(email)).toList();
        }
    }

    static String tokenIn(Mail mail) {
        Matcher m = Pattern.compile("#token=(\\S+)").matcher(mail.text());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    // ---- A13 비밀번호 변경 ----

    @Test
    void 지금_비밀번호를_맞게_넣으면_바뀐다() {
        User u = join();
        Map<String, Object> wrong = new HashMap<>(Map.of("currentPassword", "Wrong123!", "newPassword", NEW_PASSWORD));
        // 401 이면 화면이 로그인이 풀린 줄 알고 로그아웃시키므로 400 이다
        Res mismatch = call(HttpMethod.PUT, "/api/members/me/password", u.token(), wrong);
        assertThat(mismatch.status()).isEqualTo(400);
        assertThat(mismatch.code()).isEqualTo("PASSWORD_MISMATCH");
        assertThat(call(HttpMethod.PUT, "/api/members/me/password", u.token(),
                Map.of("currentPassword", PASSWORD, "newPassword", "short")).status()).isEqualTo(400);
        assertThat(call(HttpMethod.PUT, "/api/members/me/password", null,
                Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD)).status()).isEqualTo(401);

        Res ok = call(HttpMethod.PUT, "/api/members/me/password", u.token(), Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD));
        assertThat(ok.status()).isEqualTo(200);
        assertThat(loginRes(u.email(), PASSWORD).code()).isEqualTo("LOGIN_FAILED");
        assertThat(loginRes(u.email(), NEW_PASSWORD).status()).isEqualTo(200);
    }

    @Test
    void 비밀번호가_없는_소셜_가입자는_지금_비밀번호_없이_정한다() {
        User u = join();
        jdbc.update("UPDATE members SET password_hash = NULL WHERE id = ?", u.id());
        Map<String, Object> body = new HashMap<>();
        body.put("currentPassword", null);
        body.put("newPassword", NEW_PASSWORD);
        assertThat(call(HttpMethod.PUT, "/api/members/me/password", u.token(), body).status()).isEqualTo(200);
        assertThat(loginRes(u.email(), NEW_PASSWORD).status()).isEqualTo(200);
    }

    // ---- A14·A15 비밀번호 찾기 ----

    @Test
    void 찾기_링크로_한_번만_새_비밀번호를_정할_수_있다() {
        User u = join();
        Res sent = call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", u.email().toUpperCase()));
        assertThat(sent.body()).containsEntry("sent", true);
        List<Mail> mails = mailsTo(u.email());
        assertThat(mails).hasSize(1);
        String token = tokenIn(mails.get(0));

        // 1분 안에 다시 누르면 메일을 또 보내지 않는다 (답은 같다)
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", u.email())).body()).containsEntry("sent", true);
        assertThat(mailsTo(u.email())).hasSize(1);

        assertThat(call(HttpMethod.POST, "/api/auth/password/reset", null, Map.of("token", token, "newPassword", "bad")).status()).isEqualTo(400);
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset", null, Map.of("token", token, "newPassword", NEW_PASSWORD)).status()).isEqualTo(200);
        assertThat(loginRes(u.email(), NEW_PASSWORD).status()).isEqualTo(200);

        // 같은 링크는 다시 쓸 수 없다
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset", null, Map.of("token", token, "newPassword", "Again2027!")).code())
                .isEqualTo("RESET_TOKEN_INVALID");
    }

    @Test
    void 없는_이메일도_같은_답을_주고_잘못된_토큰은_400() {
        String nobody = "nobody-" + UUID.randomUUID() + "@example.com";
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", nobody)).body()).containsEntry("sent", true);
        assertThat(mailsTo(nobody)).isEmpty();
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", "not-an-email")).status()).isEqualTo(400);
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset", null, Map.of("token", "abc.def", "newPassword", NEW_PASSWORD)).code())
                .isEqualTo("RESET_TOKEN_INVALID");

        // 다른 회원의 토큰을 고쳐 써도 서명이 안 맞는다
        User u = join();
        call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", u.email()));
        String token = tokenIn(mailsTo(u.email()).get(0));
        String forged = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(((u.id() + 1) + ":" + (System.currentTimeMillis() / 1000 + 600)).getBytes()) + token.substring(token.indexOf('.'));
        assertThat(call(HttpMethod.POST, "/api/auth/password/reset", null, Map.of("token", forged, "newPassword", NEW_PASSWORD)).code())
                .isEqualTo("RESET_TOKEN_INVALID");
    }

    @Test
    void 소셜_가입자에게는_가입한_방법으로_로그인하라는_안내를_보낸다() {
        User u = join();
        jdbc.update("UPDATE members SET password_hash = NULL WHERE id = ?", u.id());
        jdbc.update("INSERT INTO social_accounts (member_id, provider, provider_user_id) VALUES (?, 'KAKAO', ?)", u.id(), "k" + u.id());
        call(HttpMethod.POST, "/api/auth/password/reset-request", null, Map.of("email", u.email()));
        List<Mail> mails = mailsTo(u.email());
        assertThat(mails).hasSize(1);
        assertThat(mails.get(0).text()).contains("카카오").doesNotContain("#token=");
    }

    // ---- H3~H5 배치 관리 ----

    User admin() {
        User u = join();
        jdbc.update("UPDATE members SET role = 'ADMIN' WHERE id = ?", u.id());
        return login(u.email(), PASSWORD);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 관리자는_배치_목록을_보고_직접_돌리고_이력을_본다() {
        User user = join();
        assertThat(call(HttpMethod.GET, "/api/admin/batch/jobs", user.token(), null).status()).isEqualTo(403);
        assertThat(call(HttpMethod.GET, "/api/admin/batch/jobs", null, null).status()).isEqualTo(401);

        User admin = admin();
        List<Map<String, Object>> jobs = (List<Map<String, Object>>) call(HttpMethod.GET, "/api/admin/batch/jobs", admin.token(), null).body().get("list");
        assertThat(jobs).extracting(j -> j.get("name"))
                .contains("applicationExpiryJob", "companionExpiryJob", "mateAutoCloseJob");

        Res run = call(HttpMethod.POST, "/api/admin/batch/jobs/mateAutoCloseJob/run", admin.token(), null);
        assertThat(run.status()).isEqualTo(200);
        assertThat(run.body()).containsEntry("jobName", "mateAutoCloseJob").containsEntry("trigger", "MANUAL")
                .containsEntry("status", "COMPLETED");
        assertThat((String) run.body().get("summary")).startsWith("마감 ");
        Object executionId = run.body().get("executionId");

        Res history = call(HttpMethod.GET, "/api/admin/batch/executions?jobName=mateAutoCloseJob&size=5", admin.token(), null);
        List<Map<String, Object>> items = (List<Map<String, Object>>) history.body().get("items");
        assertThat(items.get(0)).containsEntry("executionId", executionId);
        assertThat(items).allSatisfy(e -> assertThat(e).containsEntry("jobName", "mateAutoCloseJob"));

        Map<String, Object> job = ((List<Map<String, Object>>) call(HttpMethod.GET, "/api/admin/batch/jobs", admin.token(), null).body().get("list"))
                .stream().filter(j -> "mateAutoCloseJob".equals(j.get("name"))).findFirst().orElseThrow();
        assertThat((Map<String, Object>) job.get("lastExecution")).containsEntry("executionId", executionId);

        assertThat(call(HttpMethod.POST, "/api/admin/batch/jobs/noSuchJob/run", admin.token(), null).code()).isEqualTo("BATCH_JOB_NOT_FOUND");
        assertThat(call(HttpMethod.GET, "/api/admin/batch/executions?jobName=noSuchJob", admin.token(), null).code()).isEqualTo("BATCH_JOB_NOT_FOUND");
    }
}
