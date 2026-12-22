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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.support.CapturingMailer;

/** 실제 서버로 이메일 인증 API (A18, A19) 와 가입(A1)의 연결을 확인한다. 메일은 가짜가 받는다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "mapmates.email-verification.required=true")
@ActiveProfiles("test")
class EmailVerificationApiTest {
    private static final String PASSWORD = "Trip2026!";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    CapturingMailer mailer;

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
    Res post(String path, Object body) {
        return client.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    static String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    static Map<String, Object> joinBody(String id) {
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        return Map.of("email", id + "@example.com", "password", PASSWORD, "nickname", "t" + id, "agreements", agreements);
    }

    /** 실제 인증번호와 다른 6자리 숫자 */
    static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @Test
    void 인증번호를_받아_확인해야_가입할_수_있고_인증은_한_번만_쓴다() {
        String id = unique();
        String email = id + "@example.com";

        Res blocked = post("/api/auth/join", joinBody(id));
        assertThat(blocked.status()).isEqualTo(403);
        assertThat(blocked.code()).isEqualTo("EMAIL_NOT_VERIFIED");

        // 대소문자를 섞어 보내도 같은 이메일로 본다
        Res sent = post("/api/auth/email/code", Map.of("email", id.toUpperCase() + "@Example.com"));
        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.body()).containsEntry("expiresInSeconds", 300).containsEntry("resendAfterSeconds", 60);
        String code = mailer.codeFor(email);
        assertThat(code).matches("\\d{6}");

        // 인증번호를 받기만 해서는 가입할 수 없다
        assertThat(post("/api/auth/join", joinBody(id)).code()).isEqualTo("EMAIL_NOT_VERIFIED");

        Res mismatch = post("/api/auth/email/verify", Map.of("email", email, "code", wrong(code)));
        assertThat(mismatch.status()).isEqualTo(400);
        assertThat(mismatch.code()).isEqualTo("EMAIL_CODE_MISMATCH");

        Res verified = post("/api/auth/email/verify", Map.of("email", email, "code", code));
        assertThat(verified.status()).isEqualTo(200);
        assertThat(verified.body()).containsEntry("verified", true).containsEntry("validForSeconds", 1800);

        assertThat(post("/api/auth/join", joinBody(id)).status()).isEqualTo(200);

        // 가입에 쓴 인증으로 다른 계정을 더 만들 수 없다
        jdbc.update("DELETE FROM member_agreements WHERE member_id = (SELECT id FROM members WHERE email = ?)", email);
        jdbc.update("DELETE FROM members WHERE email = ?", email);
        assertThat(post("/api/auth/join", joinBody(id)).code()).isEqualTo("EMAIL_NOT_VERIFIED");
    }

    @Test
    void 바로_다시_보내면_429이고_가입한_이메일로는_보내지_않는다() {
        String id = unique();
        String email = id + "@example.com";
        assertThat(post("/api/auth/email/code", Map.of("email", email)).status()).isEqualTo(200);
        String first = mailer.codeFor(email);

        Res again = post("/api/auth/email/code", Map.of("email", email));
        assertThat(again.status()).isEqualTo(429);
        assertThat(again.code()).isEqualTo("EMAIL_SEND_TOO_OFTEN");
        assertThat((Integer) again.body().get("retryAfterSeconds")).isBetween(1, 60);
        // 막힌 요청은 인증번호를 바꾸지 않는다
        assertThat(mailer.codeFor(email)).isEqualTo(first);

        post("/api/auth/email/verify", Map.of("email", email, "code", first));
        assertThat(post("/api/auth/join", joinBody(id)).status()).isEqualTo(200);
        Res member = post("/api/auth/email/code", Map.of("email", email));
        assertThat(member.status()).isEqualTo(409);
        assertThat(member.code()).isEqualTo("EMAIL_DUPLICATED");
    }

    @Test
    void 다섯_번_틀리면_맞는_번호도_받지_않는다() {
        String email = unique() + "@example.com";
        post("/api/auth/email/code", Map.of("email", email));
        String code = mailer.codeFor(email);

        for (int i = 0; i < 4; i++) {
            assertThat(post("/api/auth/email/verify", Map.of("email", email, "code", wrong(code))).code())
                    .isEqualTo("EMAIL_CODE_MISMATCH");
        }
        Res fifth = post("/api/auth/email/verify", Map.of("email", email, "code", wrong(code)));
        assertThat(fifth.status()).isEqualTo(429);
        assertThat(fifth.code()).isEqualTo("EMAIL_CODE_LOCKED");
        assertThat(post("/api/auth/email/verify", Map.of("email", email, "code", code)).code()).isEqualTo("EMAIL_CODE_LOCKED");
    }

    @Test
    void 형식이_틀리거나_받은_적_없는_번호는_거절한다() {
        String email = unique() + "@example.com";
        assertThat(post("/api/auth/email/code", Map.of("email", "not-an-email")).status()).isEqualTo(400);
        assertThat(post("/api/auth/email/verify", Map.of("email", email, "code", "12345")).code()).isEqualTo("INVALID_REQUEST");
        assertThat(post("/api/auth/email/verify", Map.of("email", email, "code", "abcdef")).code()).isEqualTo("INVALID_REQUEST");

        Res never = post("/api/auth/email/verify", Map.of("email", email, "code", "123456"));
        assertThat(never.status()).isEqualTo(400);
        assertThat(never.code()).isEqualTo("EMAIL_CODE_EXPIRED");
    }

    @Test
    void 메일을_보내지_못하면_502이고_바로_다시_시도할_수_있다() {
        String email = unique() + CapturingMailer.FAILING_DOMAIN;
        Res failed = post("/api/auth/email/code", Map.of("email", email));
        assertThat(failed.status()).isEqualTo(502);
        assertThat(failed.code()).isEqualTo("EMAIL_SEND_FAILED");
        // 다시 보내기 제한에 걸리지 않고 같은 이유로 실패한다
        assertThat(post("/api/auth/email/code", Map.of("email", email)).code()).isEqualTo("EMAIL_SEND_FAILED");
    }
}
