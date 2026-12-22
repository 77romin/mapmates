package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.oauth.OAuthClient;
import com.ssafy.mapmates.oauth.OAuthException;
import com.ssafy.mapmates.oauth.OAuthUser;
import com.ssafy.mapmates.oauth.SocialProvider;

/**
 * 소셜 로그인(A9, A9-1), 가입 마무리(A17), 프로필 사진(A10, A11) 을 실제 서버와 MySQL(mapmates3_test) 로 확인한다.
 * 구글·카카오와 주고받는 부분만 가짜로 바꾼다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SocialProfileApiTest {
    private static final String PASSWORD = "Trip2026!";
    private static final String FRONT_CALLBACK = "http://localhost:5173/oauth/callback";

    @Value("${local.server.port}")
    int port;
    @Value("${mapmates.upload-dir}")
    String uploadDir;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoBean
    OAuthClient oauthClient;

    RestClient client;
    /** 302 를 따라가지 않고 Location 과 Set-Cookie 를 그대로 본다. */
    HttpClient browser = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        when(oauthClient.isConfigured(SocialProvider.GOOGLE)).thenReturn(true);
        when(oauthClient.isConfigured(SocialProvider.KAKAO)).thenReturn(false);
        when(oauthClient.authorizeUrl(eq(SocialProvider.GOOGLE), anyString()))
                .thenAnswer(inv -> "https://provider.test/auth?state=" + inv.getArgument(1));
    }

    @SuppressWarnings("unchecked")
    Res call(HttpMethod method, String path, String token, Object body) {
        RestClient.RequestBodySpec spec = client.method(method).uri(path);
        if (token != null) spec.header("Authorization", "Bearer " + token);
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    @SuppressWarnings("unchecked")
    Res upload(String token, String field, String filename, byte[] bytes) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add(field, new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        RestClient.RequestBodySpec spec = client.put().uri("/api/members/me/profile-image");
        if (token != null) spec.header("Authorization", "Bearer " + token);
        return spec.contentType(MediaType.MULTIPART_FORM_DATA).body(form)
                .exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    HttpResponse<byte[]> get(String path, String cookie) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (cookie != null) req.header("Cookie", cookie);
        return browser.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    /** A9 를 불러 state 쿠키 값을 받는다. */
    String startLogin() throws Exception {
        HttpResponse<byte[]> res = get("/api/auth/oauth2/google", null);
        assertThat(res.statusCode()).isEqualTo(302);
        String cookie = res.headers().firstValue("Set-Cookie").orElseThrow();
        return cookie.substring("oauth_state=".length(), cookie.indexOf(';'));
    }

    /** 로그인 화면을 거쳐 콜백까지 온 브라우저처럼 A9-1 을 부르고, 돌려보낸 주소의 # 뒤를 읽는다. */
    Map<String, String> loginWith(String code) throws Exception {
        String state = startLogin();
        HttpResponse<byte[]> res = get("/api/auth/oauth2/google/callback?code=" + code + "&state="
                + URLEncoder.encode(state, StandardCharsets.UTF_8), "oauth_state=" + state);
        return fragment(res);
    }

    static Map<String, String> fragment(HttpResponse<byte[]> res) {
        assertThat(res.statusCode()).isEqualTo(302);
        String location = res.headers().firstValue("Location").orElseThrow();
        assertThat(location).startsWith(FRONT_CALLBACK + "#");
        Map<String, String> values = new HashMap<>();
        for (String pair : location.substring(location.indexOf('#') + 1).split("&")) {
            String[] kv = pair.split("=", 2);
            values.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return values;
    }

    static String unique() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    static List<Map<String, Object>> agreements(boolean terms) {
        return List.of(Map.of("code", "TERMS", "agreed", terms), Map.of("code", "PRIVACY", "agreed", true),
                Map.of("code", "AGE14", "agreed", true), Map.of("code", "MARKETING", "agreed", false));
    }

    Map<String, Object> joinAndLogin(String id) {
        Res join = call(HttpMethod.POST, "/api/auth/join", null, Map.of("email", id + "@example.com",
                "password", PASSWORD, "nickname", "t" + id, "agreements", agreements(true)));
        assertThat(join.status()).isEqualTo(200);
        Res login = call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", id + "@example.com", "password", PASSWORD));
        return Map.of("token", login.body().get("token"), "memberId", join.body().get("memberId"));
    }

    static byte[] image(String format) throws Exception {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        img.setRGB(3, 3, 0x3366CC);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    Path fileOf(String url) {
        return Path.of(uploadDir).toAbsolutePath().resolve("profile").resolve(url.substring(url.lastIndexOf('/') + 1));
    }

    @Test
    void 로그인을_시작하면_state를_쿠키에_담고_로그인_화면으로_보낸다() throws Exception {
        HttpResponse<byte[]> res = get("/api/auth/oauth2/google", null);
        assertThat(res.statusCode()).isEqualTo(302);
        String cookie = res.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie).startsWith("oauth_state=").contains("HttpOnly").contains("SameSite=Lax").contains("Path=/api/auth/oauth2");
        String state = cookie.substring("oauth_state=".length(), cookie.indexOf(';'));
        assertThat(res.headers().firstValue("Location")).contains("https://provider.test/auth?state=" + state);
    }

    @Test
    void 모르는_로그인_방식과_꺼진_로그인_방식은_이유를_붙여_프론트로_돌려보낸다() throws Exception {
        assertThat(fragment(get("/api/auth/oauth2/naver", null))).containsEntry("error", "OAUTH_PROVIDER_UNSUPPORTED");
        assertThat(fragment(get("/api/auth/oauth2/kakao", null))).containsEntry("error", "OAUTH_NOT_CONFIGURED");
        assertThat(fragment(get("/api/auth/oauth2/kakao/callback?code=x&state=y", "oauth_state=y")))
                .containsEntry("error", "OAUTH_NOT_CONFIGURED");
    }

    @Test
    void 처음_온_소셜_회원은_가입을_마무리해야_다른_기능을_쓴다() throws Exception {
        String id = unique();
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id))
                .thenReturn(new OAuthUser("sub-" + id, id.toUpperCase() + "@Example.com", true));

        Map<String, String> first = loginWith("code-" + id);
        assertThat(first).containsEntry("needsProfile", "true").containsEntry("needsTravelProfile", "true").doesNotContainKey("error");
        String token = first.get("token");

        Res me = call(HttpMethod.GET, "/api/members/me", token, null);
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.body()).containsEntry("needsProfile", true).containsEntry("hasPassword", false)
                .containsEntry("email", id + "@example.com").containsEntry("socialProviders", List.of("GOOGLE"));
        assertThat(me.body().get("nickname")).isNull();
        int memberId = (Integer) me.body().get("id");

        // 가입을 마무리하기 전에는 다른 기능을 막는다
        Map<String, Object> travel = Map.of("pace", 3, "interests", List.of("FOOD"));
        Res blocked = call(HttpMethod.PUT, "/api/members/me/profile", token, travel);
        assertThat(blocked.status()).isEqualTo(403);
        assertThat(blocked.code()).isEqualTo("SIGNUP_INCOMPLETE");
        assertThat(call(HttpMethod.GET, "/api/mates/companions", token, null).code()).isEqualTo("SIGNUP_INCOMPLETE");
        // 닉네임 확인과 사진은 가입 마무리 화면에서 쓴다
        assertThat(call(HttpMethod.GET, "/api/members/nickname/check?nickname=s" + id, token, null).status()).isEqualTo(200);
        assertThat(upload(token, "image", "me.png", image("png")).status()).isEqualTo(200);

        Map<String, Object> signup = new HashMap<>(Map.of("nickname", "s" + id, "gender", "FEMALE", "birthYear", 1998,
                "agreements", agreements(false)));
        assertThat(call(HttpMethod.POST, "/api/members/me/signup", token, signup).code()).isEqualTo("REQUIRED_AGREEMENT_MISSING");
        signup.put("agreements", agreements(true));
        signup.put("nickname", "x");
        assertThat(call(HttpMethod.POST, "/api/members/me/signup", token, signup).code()).isEqualTo("INVALID_REQUEST");
        signup.put("nickname", "s" + id);
        Res done = call(HttpMethod.POST, "/api/members/me/signup", token, signup);
        assertThat(done.status()).isEqualTo(200);
        assertThat(done.body()).containsEntry("memberId", memberId).containsEntry("nickname", "s" + id)
                .containsEntry("needsTravelProfile", true);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_agreements WHERE member_id = ?", Integer.class, memberId))
                .isEqualTo(4);
        assertThat(jdbc.queryForMap("SELECT gender, birth_year FROM members WHERE id = ?", memberId))
                .containsEntry("gender", "FEMALE");
        // 여행 성향을 넣기 전에도 가입 때 받은 성별·출생연도를 내려준다 (화면이 폼에 채워 두어야 저장할 때 지워지지 않는다)
        Map<String, Object> meBeforeTravel = call(HttpMethod.GET, "/api/members/me", token, null).body();
        assertThat(meBeforeTravel).containsEntry("gender", "FEMALE").containsEntry("birthYear", 1998);
        assertThat(meBeforeTravel.get("travelProfile")).isNull();

        // 같은 토큰으로 이어서 쓸 수 있고, 두 번 마무리할 수는 없다
        assertThat(call(HttpMethod.PUT, "/api/members/me/profile", token, travel).status()).isEqualTo(200);
        Res again = call(HttpMethod.POST, "/api/members/me/signup", token, signup);
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("SIGNUP_ALREADY_DONE");

        // 다시 로그인하면 같은 회원이고 더 채울 것이 없다
        Map<String, String> second = loginWith("code-" + id);
        assertThat(second).containsEntry("needsProfile", "false").containsEntry("needsTravelProfile", "false");
        assertThat(call(HttpMethod.GET, "/api/members/me", second.get("token"), null).body()).containsEntry("id", memberId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts WHERE provider_user_id = ?", Integer.class, "sub-" + id))
                .isEqualTo(1);
    }

    @Test
    void 닉네임이_겹치면_가입을_마무리할_수_없다() throws Exception {
        String id = unique();
        joinAndLogin(id);
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id)).thenReturn(new OAuthUser("sub-" + id, null, false));
        String token = loginWith("code-" + id).get("token");

        Res res = call(HttpMethod.POST, "/api/members/me/signup", token, Map.of("nickname", "t" + id, "agreements", agreements(true)));
        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("NICKNAME_DUPLICATED");
        // 성별·출생연도 없이도 마무리할 수 있다
        assertThat(call(HttpMethod.POST, "/api/members/me/signup", token,
                Map.of("nickname", "u" + id, "agreements", agreements(true))).status()).isEqualTo(200);
    }

    @Test
    void state가_맞지_않거나_로그인을_취소하면_회원을_만들지_않는다() throws Exception {
        String id = unique();
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id)).thenReturn(new OAuthUser("sub-" + id, null, false));
        String state = startLogin();
        String q = "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);

        // 쿠키가 없는 브라우저, 쿠키와 다른 state, 서버가 만들지 않은 state
        assertThat(fragment(get("/api/auth/oauth2/google/callback?code=code-" + id + q, null)))
                .containsEntry("error", "OAUTH_STATE_INVALID").doesNotContainKey("token");
        assertThat(fragment(get("/api/auth/oauth2/google/callback?code=code-" + id + q, "oauth_state=" + startLogin())))
                .containsEntry("error", "OAUTH_STATE_INVALID");
        assertThat(fragment(get("/api/auth/oauth2/google/callback?code=code-" + id + "&state=abc.9999999999.sig", "oauth_state=abc.9999999999.sig")))
                .containsEntry("error", "OAUTH_STATE_INVALID");
        // 로그인 화면에서 취소
        assertThat(fragment(get("/api/auth/oauth2/google/callback?error=access_denied" + q, "oauth_state=" + state)))
                .containsEntry("error", "OAUTH_CANCELLED");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts WHERE provider_user_id = ?", Integer.class, "sub-" + id))
                .isZero();
    }

    @Test
    void 구글_카카오에서_정보를_받지_못하면_실패로_돌려보낸다() throws Exception {
        when(oauthClient.fetchUser(any(), eq("bad-code"))).thenThrow(new OAuthException("토큰 요청이 400 로 실패했다"));
        assertThat(loginWith("bad-code")).containsEntry("error", "OAUTH_FAILED").doesNotContainKey("token");
    }

    @Test
    void 이미_가입한_이메일에는_소셜_로그인을_자동으로_붙이지_않는다() throws Exception {
        String id = unique();
        joinAndLogin(id);
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id))
                .thenReturn(new OAuthUser("sub-" + id, id + "@example.com", true));

        assertThat(loginWith("code-" + id)).containsEntry("error", "EMAIL_DUPLICATED").doesNotContainKey("token");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts WHERE provider_user_id = ?", Integer.class, "sub-" + id))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM members WHERE email = ?", Integer.class, id + "@example.com"))
                .isEqualTo(1);
    }

    @Test
    void 확인되지_않은_이메일은_로그인_이메일로_두지_않는다() throws Exception {
        String id = unique();
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id))
                .thenReturn(new OAuthUser("sub-" + id, id + "@example.com", false));
        String token = loginWith("code-" + id).get("token");
        assertThat(call(HttpMethod.GET, "/api/members/me", token, null).body().get("email")).isNull();
    }

    @Test
    void 정지된_소셜_회원은_로그인할_수_없다() throws Exception {
        String id = unique();
        when(oauthClient.fetchUser(SocialProvider.GOOGLE, "code-" + id)).thenReturn(new OAuthUser("sub-" + id, null, false));
        String token = loginWith("code-" + id).get("token");
        int memberId = (Integer) call(HttpMethod.GET, "/api/members/me", token, null).body().get("id");
        jdbc.update("UPDATE members SET account_status = 'SUSPENDED' WHERE id = ?", memberId);

        assertThat(loginWith("code-" + id)).containsEntry("error", "ACCOUNT_SUSPENDED").doesNotContainKey("token");
    }

    @Test
    void 사진을_올리고_바꾸고_지운다() throws Exception {
        Map<String, Object> user = joinAndLogin(unique());
        String token = (String) user.get("token");
        int memberId = (Integer) user.get("memberId");

        byte[] png = image("png");
        Res first = upload(token, "image", "me.png", png);
        assertThat(first.status()).isEqualTo(200);
        String pngUrl = (String) first.body().get("profileImageUrl");
        assertThat(pngUrl).matches("/images/profile/" + memberId + "_\\d+\\.png");
        HttpResponse<byte[]> served = get(pngUrl, null);
        assertThat(served.statusCode()).isEqualTo(200);
        assertThat(served.body()).isEqualTo(png);
        assertThat(call(HttpMethod.GET, "/api/members/me", token, null).body()).containsEntry("profileImageUrl", pngUrl);
        assertThat(call(HttpMethod.GET, "/api/members/" + memberId + "/profile", token, null).body())
                .containsEntry("profileImageUrl", pngUrl);

        // 확장자를 속여도 내용으로 판단한다. 새 사진을 올리면 이전 파일은 지운다
        Res second = upload(token, "image", "photo.png", image("jpg"));
        String jpgUrl = (String) second.body().get("profileImageUrl");
        assertThat(jpgUrl).matches("/images/profile/" + memberId + "_\\d+\\.jpg");
        assertThat(Files.exists(fileOf(pngUrl))).isFalse();
        assertThat(Files.exists(fileOf(jpgUrl))).isTrue();

        Res deleted = call(HttpMethod.DELETE, "/api/members/me/profile-image", token, null);
        assertThat(deleted.status()).isEqualTo(200);
        assertThat(deleted.body()).containsEntry("profileImageUrl", "/images/profile/default.png");
        assertThat(Files.exists(fileOf(jpgUrl))).isFalse();
        assertThat(get(jpgUrl, null).statusCode()).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT profile_image_key FROM members WHERE id = ?", String.class, memberId)).isNull();
        // 사진이 없어도 지우기는 성공이고, 기본 이미지는 서버가 준다
        assertThat(call(HttpMethod.DELETE, "/api/members/me/profile-image", token, null).status()).isEqualTo(200);
        assertThat(get("/images/profile/default.png", null).statusCode()).isEqualTo(200);
    }

    @Test
    void 탈퇴하면_올린_프로필_사진_파일도_지운다() throws Exception {
        String token = (String) joinAndLogin(unique()).get("token");
        String url = (String) upload(token, "image", "me.png", image("png")).body().get("profileImageUrl");
        assertThat(Files.exists(fileOf(url))).isTrue();

        // 탈퇴에 실패하면 파일은 남는다
        assertThat(call(HttpMethod.DELETE, "/api/members/me", token, Map.of("confirmText", "아니오")).status()).isEqualTo(400);
        assertThat(Files.exists(fileOf(url))).isTrue();

        assertThat(call(HttpMethod.DELETE, "/api/members/me", token, Map.of("confirmText", "탈퇴")).status()).isEqualTo(200);
        assertThat(Files.exists(fileOf(url))).isFalse();
    }

    @Test
    void 사진이_아니거나_너무_크면_받지_않는다() throws Exception {
        String token = (String) joinAndLogin(unique()).get("token");

        Res text = upload(token, "image", "me.png", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThat(text.status()).isEqualTo(400);
        assertThat(text.code()).isEqualTo("INVALID_IMAGE");
        // PNG 처럼 시작하지만 열리지 않는 파일
        byte[] broken = new byte[64];
        System.arraycopy(image("png"), 0, broken, 0, 8);
        assertThat(upload(token, "image", "me.png", broken).code()).isEqualTo("INVALID_IMAGE");
        assertThat(upload(token, "image", "me.gif", image("gif")).code()).isEqualTo("INVALID_IMAGE");
        assertThat(upload(token, "file", "me.png", image("png")).code()).isEqualTo("INVALID_REQUEST");
        assertThat(upload(null, "image", "me.png", image("png")).status()).isEqualTo(401);
        assertThat(call(HttpMethod.DELETE, "/api/members/me/profile-image", null, null).status()).isEqualTo(401);

        byte[] large = new byte[5 * 1024 * 1024 + 1024];
        System.arraycopy(image("png"), 0, large, 0, 8);
        Res tooLarge = upload(token, "image", "big.png", large);
        assertThat(tooLarge.status()).isEqualTo(413);
        assertThat(tooLarge.code()).isEqualTo("IMAGE_TOO_LARGE");
    }
}
