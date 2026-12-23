package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.llm.LlmClient;
import com.ssafy.mapmates.llm.LlmException;
import com.ssafy.mapmates.llm.LlmReply;

import tools.jackson.databind.ObjectMapper;

/** 문장에서 조건 뽑기(E1)와 추천 이유 설명(E3). 실제 LLM 대신 가짜 응답으로 서버의 검증·변환·대체를 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MatchLlmApiTest {
    private static final String PASSWORD = "Trip2026!";
    private static final String DAY_START = "2027-03-10T00:00:00+09:00";
    private static final String DAY_END = "2027-03-11T00:00:00+09:00";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ObjectMapper json;
    @MockitoBean
    LlmClient llm;

    RestClient client;
    int attractionJp;
    String cityName;
    int cityId;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> map(String key) {
            return (Map<String, Object>) body.get(key);
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list(String key) {
            return (List<Map<String, Object>>) body.get(key);
        }
    }

    record User(int id, String token) {
    }

    @BeforeEach
    void setUp() {
        reset(llm);
        client = RestClient.create("http://localhost:" + port);
        jdbc.update("UPDATE mate_posts SET status = 'ENDED' WHERE status = 'OPEN'");
        attractionJp = insert("INSERT INTO attractions (title, country_code) VALUES ('니시키 시장', 'JP')");
        // 테스트마다 다른 이름의 도시를 만든다. 문장에 이 이름을 넣는다
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        cityName = "교토" + suffix;
        cityId = insert("INSERT INTO cities (country_code, name_ko, name_en, latitude, longitude, time_zone) "
                + "VALUES ('JP', ?, ?, 35.0, 135.7, 'Asia/Tokyo')", cityName, "Kyoto" + suffix);
    }

    // ---- 도우미 ----

    @SuppressWarnings("unchecked")
    Res call(String path, User user, Object body) {
        RestClient.RequestBodySpec spec = client.method(HttpMethod.POST).uri(path);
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

    User traveler(int pace, String... interests) {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD, "nickname", "t" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD)).retrieve().body(Map.class);
        int memberId = (Integer) joined.get("memberId");
        jdbc.update("UPDATE members SET pace = ?, gender = 'FEMALE', interests = CAST(? AS JSON) WHERE id = ?", pace,
                "[\"" + String.join("\",\"", interests) + "\"]", memberId);
        return new User(memberId, (String) login.get("token"));
    }

    /** 도쿄 시각 3월 10일 hour시부터 2시간 공개 일정 하나가 있는 모집글. */
    int post(User host, String title, int hourJst, String softPreferences) {
        int planId = insert("INSERT INTO plans (member_id, title, time_zone) VALUES (?, '여행', 'Asia/Tokyo')", host.id());
        int startUtc = hourJst - 9;
        String s = String.format("2027-03-10 %02d:00:00", startUtc);
        String e = String.format("2027-03-10 %02d:00:00", startUtc + 2);
        insert("INSERT INTO plan_items (plan_id, attraction_no, cost, cost_known, start_at_utc, end_at_utc, is_public, is_open) "
                + "VALUES (?, ?, 30000, 1, ?, ?, 1, 1)", planId, attractionJp, s, e);
        int postId = insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, ?, 'FOOD')", planId, host.id(), title);
        if (softPreferences != null) {
            jdbc.update("UPDATE mate_posts SET soft_preferences = CAST(? AS JSON) WHERE id = ?", softPreferences, postId);
        }
        return postId;
    }

    Map<String, Object> searchCriteria() {
        Map<String, Object> c = new HashMap<>();
        c.put("destinations", List.of(Map.of("countryCode", "JP")));
        c.put("availableWindows", List.of(Map.of("start", DAY_START, "end", DAY_END, "timeZone", "Asia/Tokyo")));
        c.put("hardConstraints", Map.of("maxBudgetKrw", 50000));
        c.put("softPreferences", Map.of("preferredInterests", List.of("FOOD")));
        c.put("unresolvedFields", List.of());
        c.put("confirmed", true);
        return c;
    }

    void llmAnswers(String text) {
        when(llm.call(anyString(), anyString(), anyDouble(), any(Duration.class))).thenReturn(new LlmReply(text, 120, 80, 900));
    }

    static String day(int plusDays) {
        return LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(plusDays).toString();
    }

    // ---- E1 조건 뽑기 ----

    @Test
    @SuppressWarnings("unchecked")
    void 문장에서_조건을_뽑아_확인_전_조건으로_주고_실행을_남긴다() {
        User me = traveler(3, "FOOD");
        String date = day(10);
        String query = date + " " + cityName + "에서 하루 같이 다닐 여자 동행 구해요. 예산은 10만 원 안으로요.";
        llmAnswers("""
                ```json
                {"destinations":[{"countryCode":"JP","placeName":"%s"}],
                 "dates":[{"date":"%s","startTime":null,"endTime":null}],
                 "declaredPurpose":null,"budget":{"amountKrw":100000,"kind":"MAX"},
                 "hard":{"minSharedMinutes":null,"allowedPartnerGenders":["FEMALE"],"allowedPartnerPurposes":[],"requiredPartnerInterests":[]},
                 "soft":{"preferredPace":null,"preferredInterests":[],"preferredStartTime":null},
                 "fieldSources":[{"field":"destinations","text":"%s"},{"field":"dates","text":"%s"},
                   {"field":"hard.allowedPartnerGenders","text":"여자 동행"},{"field":"budget","text":"10만 원 안으로"}],
                 "unresolved":[],"questions":[]}
                ```""".formatted(cityName, date, cityName, date));

        Res res = call("/api/match/criteria", me, Map.of("queryText", query, "timeZone", "Asia/Seoul"));

        assertThat(res.status()).isEqualTo(200);
        Map<String, Object> c = res.map("criteria");
        assertThat(c).containsEntry("confirmed", false).containsEntry("unresolvedFields", List.of());
        assertThat((List<Map<String, Object>>) c.get("destinations")).singleElement()
                .satisfies(d -> assertThat(d).containsEntry("countryCode", "JP").containsEntry("cityId", cityId));
        assertThat((List<Map<String, Object>>) c.get("availableWindows")).singleElement().satisfies(w -> {
            assertThat(w.get("start").toString()).startsWith(date + "T00:00").endsWith("+09:00");
            assertThat(w.get("end").toString()).startsWith(LocalDate.parse(date).plusDays(1) + "T00:00");
            assertThat(w).containsEntry("timeZone", "Asia/Tokyo");
        });
        assertThat((Map<String, Object>) c.get("hardConstraints")).containsEntry("maxBudgetKrw", 100000)
                .containsEntry("allowedPartnerGenders", List.of("FEMALE"));
        assertThat(res.list("fieldSources")).hasSize(4);
        assertThat(res.body().get("questions")).isEqualTo(List.of());

        int runId = (Integer) res.body().get("runId");
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE id = ?", runId);
        assertThat(run).containsEntry("member_id", me.id()).containsEntry("query_text", query).containsEntry("prompt_tokens", 120)
                .containsEntry("completion_tokens", 80).containsEntry("llm_latency_ms", 900).containsEntry("llm_success", true);
        assertThat(run.get("result_count")).isNull();

        // 확인한 조건으로 같은 실행을 이어서 검색한다 (E2)
        Map<String, Object> confirmed = new HashMap<>(c);
        confirmed.put("confirmed", true);
        Res searched = call("/api/match/runs", me, Map.of("runId", runId, "criteria", confirmed));
        assertThat(searched.status()).isEqualTo(200);
        assertThat(searched.body()).containsEntry("runId", runId);
        assertThat(jdbc.queryForObject("SELECT result_count FROM match_runs WHERE id = ?", Integer.class, runId)).isNotNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void 원문에_없는_값과_목록_밖_코드는_지우고_정도_예산은_선호_범위로_바꾼다() {
        User me = traveler(3, "FOOD");
        String date = day(5);
        String query = date + " " + cityName + " 맛집 같이 돌 분! 예산은 10만 원 정도요.";
        llmAnswers("""
                {"destinations":[{"countryCode":"JP","placeName":"%s"},{"countryCode":"JP","placeName":"오사카"}],
                 "dates":[{"date":"%s"}],
                 "declaredPurpose":"FOOD","budget":{"amountKrw":100000,"kind":"APPROX"},
                 "hard":{"allowedPartnerGenders":["FEMALE"],"requiredPartnerInterests":["HIKING"]},
                 "soft":{"preferredPace":3,"preferredInterests":["FOOD"]},
                 "fieldSources":[{"field":"destinations","text":"%s"},{"field":"dates","text":"%s"},
                   {"field":"declaredPurpose","text":"맛집 같이 돌"},{"field":"budget","text":"10만 원 정도"},
                   {"field":"hard.allowedPartnerGenders","text":"여자분만"},
                   {"field":"hard.requiredPartnerInterests","text":"맛집"},
                   {"field":"soft.preferredPace","text":"천천히 걷는"}],
                 "unresolved":["age"],"questions":["몇 시에 만날까요?"]}""".formatted(cityName, date, cityName, date));

        Res res = call("/api/match/criteria", me, Map.of("queryText", query));

        assertThat(res.status()).isEqualTo(200);
        Map<String, Object> c = res.map("criteria");
        // 문장에 없는 오사카, "여자분만", "천천히 걷는" 은 지운다
        assertThat((List<?>) c.get("destinations")).hasSize(1);
        Map<String, Object> hard = (Map<String, Object>) c.get("hardConstraints");
        assertThat((List<?>) hard.get("allowedPartnerGenders")).isEmpty();
        assertThat((List<?>) hard.get("requiredPartnerInterests")).isEmpty();
        Map<String, Object> soft = (Map<String, Object>) c.get("softPreferences");
        assertThat(soft.get("preferredPace")).isNull();
        assertThat((Map<String, Object>) soft.get("preferredBudget")).containsEntry("minKrw", 80000).containsEntry("maxKrw", 120000);
        assertThat(hard.get("maxBudgetKrw")).isNull();
        assertThat(c).containsEntry("declaredPurpose", "FOOD");
        // 목록 밖 코드(HIKING)는 해석하지 못한 칸으로 남긴다. 모르는 칸 이름(age)은 버린다
        assertThat(c).containsEntry("unresolvedFields", List.of("hard.requiredPartnerInterests"));
        assertThat(res.list("fieldSources")).extracting(s -> s.get("field"))
                .containsExactly("destinations", "dates", "declaredPurpose", "budget");
        assertThat(res.body().get("questions")).isEqualTo(List.of("몇 시에 만날까요?"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 속도를_글자로_답해도_숫자로_바꿔_조건을_살린다() {
        User me = traveler(3, "FOOD");
        String date = day(7);
        String query = date + " " + cityName + " 천천히 다닐 사람";
        // 실제 GMS 가 "SLOW" 로 답해서 조건 전체가 503 으로 떨어졌던 경우
        llmAnswers("""
                {"destinations":[{"countryCode":"JP","placeName":"%s"}],"dates":[{"date":"%s"}],
                 "soft":{"preferredPace":"SLOW","preferredInterests":[]},
                 "fieldSources":[{"field":"destinations","text":"%s"},{"field":"dates","text":"%s"},
                   {"field":"soft.preferredPace","text":"천천히"}],
                 "unresolved":[],"questions":[]}""".formatted(cityName, date, cityName, date));

        Res res = call("/api/match/criteria", me, Map.of("queryText", query));

        assertThat(res.status()).isEqualTo(200);
        Map<String, Object> soft = (Map<String, Object>) res.map("criteria").get("softPreferences");
        assertThat(soft).containsEntry("preferredPace", 2);
        assertThat(res.list("fieldSources")).extracting(s -> s.get("field")).contains("soft.preferredPace");
        assertThat(jdbc.queryForObject("SELECT llm_success FROM match_runs WHERE id = ?", Boolean.class, res.body().get("runId"))).isTrue();

        // 모르는 말이면 속도 칸만 비우고 나머지 조건은 그대로 준다
        llmAnswers("""
                {"destinations":[{"countryCode":"JP","placeName":"%s"}],"dates":[{"date":"%s"}],
                 "soft":{"preferredPace":"아무렇게나"},
                 "fieldSources":[{"field":"destinations","text":"%s"}],"unresolved":[],"questions":[]}""".formatted(cityName, date, cityName));
        Res unknown = call("/api/match/criteria", me, Map.of("queryText", query));
        assertThat(unknown.status()).isEqualTo(200);
        assertThat(((Map<String, Object>) unknown.map("criteria").get("softPreferences")).get("preferredPace")).isNull();
        assertThat((List<?>) unknown.map("criteria").get("destinations")).hasSize(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 도_이름과_띄어쓴_여행지도_시도와_구군으로_찾는다() {
        User me = traveler(3, "FOOD");
        String suffix = UUID.randomUUID().toString().substring(0, 4);
        int sido = 900 + (int) (Math.random() * 90);
        jdbc.update("DELETE FROM guguns WHERE sido_code = ?", sido);
        jdbc.update("INSERT INTO sidos (sido_code, sido_name) VALUES (?, ?) ON DUPLICATE KEY UPDATE sido_name = VALUES(sido_name)",
                sido, "시험" + suffix + "특별자치도");
        jdbc.update("INSERT INTO guguns (sido_code, gugun_code, gugun_name) VALUES (?, 7, ?)", sido, "산골" + suffix + "군");
        String date = day(10);

        // "강원도"처럼 도를 붙여 말해도 "강원특별자치도"를 찾는다
        String province = "시험" + suffix + "도";
        llmAnswers("""
                {"destinations":[{"countryCode":"KR","placeName":"%s"}],"dates":[{"date":"%s"}],
                 "fieldSources":[{"field":"destinations","text":"%s"},{"field":"dates","text":"%s"}],"unresolved":[],"questions":[]}"""
                .formatted(province, date, province, date));
        Res res = call("/api/match/criteria", me, Map.of("queryText", date + " " + province + " 여행 같이 가요"));
        assertThat((List<Map<String, Object>>) res.map("criteria").get("destinations")).singleElement()
                .satisfies(d -> assertThat(d).containsEntry("areaCode", sido).containsEntry("siGunGuCode", null));

        // "강원도 설악산"처럼 띄어 쓰면 뒤 낱말부터(더 좁은 곳 먼저) 찾는다
        String place = province + " 산골" + suffix;
        llmAnswers("""
                {"destinations":[{"countryCode":"KR","placeName":"%s"}],"dates":[{"date":"%s"}],
                 "fieldSources":[{"field":"destinations","text":"%s"},{"field":"dates","text":"%s"}],"unresolved":[],"questions":[]}"""
                .formatted(place, date, place, date));
        res = call("/api/match/criteria", me, Map.of("queryText", date + " " + place + " 여행 같이 가요"));
        assertThat((List<Map<String, Object>>) res.map("criteria").get("destinations")).singleElement()
                .satisfies(d -> assertThat(d).containsEntry("areaCode", sido).containsEntry("siGunGuCode", 7));
        assertThat(res.map("criteria")).containsEntry("unresolvedFields", List.of());
    }

    @Test
    void 날짜와_여행지가_없으면_비워_두고_되묻는다() {
        User me = traveler(3, "FOOD");
        llmAnswers("""
                {"destinations":[],"dates":[{"date":"2020-01-01"}],"fieldSources":[{"field":"dates","text":"동행"}],
                 "unresolved":[],"questions":[]}""");

        Res res = call("/api/match/criteria", me, Map.of("queryText", "동행 구해요"));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.map("criteria")).containsEntry("destinations", List.of()).containsEntry("availableWindows", List.of())
                .containsEntry("unresolvedFields", List.of("dates"));
        assertThat(res.body().get("questions")).isEqualTo(List.of("어디로 가시나요?"));
    }

    @Test
    void JSON_을_못_읽으면_한_번만_다시_부른다() {
        User me = traveler(3, "FOOD");
        when(llm.call(anyString(), anyString(), anyDouble(), any(Duration.class)))
                .thenReturn(new LlmReply("죄송해요, 다시 말씀해 주세요", 50, 10, 300))
                .thenReturn(new LlmReply("{\"destinations\":[],\"dates\":[],\"fieldSources\":[]}", 60, 20, 400));

        Res res = call("/api/match/criteria", me, Map.of("queryText", "도쿄 동행"));

        assertThat(res.status()).isEqualTo(200);
        verify(llm, times(2)).call(anyString(), anyString(), anyDouble(), any(Duration.class));
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE id = ?", res.body().get("runId"));
        assertThat(run).containsEntry("prompt_tokens", 110).containsEntry("completion_tokens", 30).containsEntry("llm_success", true);
    }

    @Test
    void LLM_이_답하지_않으면_503_과_폼_안내를_주고_실패를_남긴다() {
        User me = traveler(3, "FOOD");
        when(llm.call(anyString(), anyString(), anyDouble(), any(Duration.class)))
                .thenThrow(new LlmException("시간 초과", 8000, null));
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM match_runs WHERE member_id = ?", Integer.class, me.id());

        Res res = call("/api/match/criteria", me, Map.of("queryText", "도쿄 동행 구해요"));

        assertThat(res.status()).isEqualTo(503);
        assertThat(res.body()).containsEntry("code", "LLM_UNAVAILABLE").containsEntry("fallback", "FORM");
        verify(llm, times(1)).call(anyString(), anyString(), anyDouble(), any(Duration.class));
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE member_id = ? ORDER BY id DESC LIMIT 1", me.id());
        assertThat(run).containsEntry("llm_success", false).containsEntry("llm_latency_ms", 8000);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM match_runs WHERE member_id = ?", Integer.class, me.id())).isEqualTo(before + 1);
    }

    @Test
    void 빈_문장과_긴_문장은_받지_않는다() {
        User me = traveler(3, "FOOD");
        assertThat(call("/api/match/criteria", me, Map.of("queryText", "  ")).status()).isEqualTo(400);
        assertThat(call("/api/match/criteria", me, Map.of("queryText", "가".repeat(501))).status()).isEqualTo(400);
        assertThat(call("/api/match/criteria", null, Map.of("queryText", "도쿄")).status()).isEqualTo(401);
        verify(llm, never()).call(anyString(), anyString(), anyDouble(), any(Duration.class));
    }

    // ---- E3 이유 설명 ----

    /** 추천 4개가 나오는 검색. runId 와 순위대로의 resultId 를 준다. */
    @SuppressWarnings("unchecked")
    List<Integer> searchFour(User me) {
        for (int i = 0; i < 4; i++) post(traveler(3, "FOOD"), "니시키 시장 동행 " + (char) ('가' + i), 10 + i, "{\"preferredPace\": 5}");
        Res res = call("/api/match/runs", me, Map.of("criteria", searchCriteria()));
        assertThat(res.status()).isEqualTo(200);
        List<Integer> ids = new ArrayList<>();
        ids.add((Integer) res.body().get("runId"));
        res.list("results").forEach(r -> ids.add((Integer) r.get("resultId")));
        assertThat(ids).hasSize(5);
        return ids;
    }

    /** 입력 근거를 빠짐없이 쓰는 올바른 설명. 숫자는 쓰지 않는다. */
    @SuppressWarnings("unchecked")
    String goodExplanations(String user) {
        Map<String, Object> input = json.readValue(user, Map.class);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : (List<Map<String, Object>>) input.get("results")) {
            List<Map<String, Object>> points = new ArrayList<>();
            for (Map<String, Object> f : (List<Map<String, Object>>) r.get("facts")) {
                String kind = switch ((String) f.get("kind")) {
                    case "MATCH" -> "MATCH";
                    case "DIFFERENCE" -> "ADJUST";
                    default -> "UNKNOWN";
                };
                String text = switch (kind) {
                    case "MATCH" -> "이 점은 잘 맞아요.";
                    case "ADJUST" -> "이 점은 차이가 있어요. 미리 이야기해 보세요.";
                    default -> "이 점은 비교하지 못했어요.";
                };
                if (points.size() < 5) points.add(Map.of("kind", kind, "factIds", List.of(f.get("id")), "text", text));
            }
            out.add(Map.of("postId", r.get("postId"), "summary", "니시키 시장을 함께 둘러볼 수 있어요.", "points", points));
        }
        return json.writeValueAsString(Map.of("explanations", out));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 상위_3개는_한_번에_LLM_으로_설명하고_다시_부르면_캐시를_쓴다() {
        User me = traveler(3, "FOOD");
        List<Integer> ids = searchFour(me);
        int runId = ids.get(0);
        List<String> users = new ArrayList<>();
        when(llm.call(anyString(), anyString(), anyDouble(), any(Duration.class))).thenAnswer(inv -> {
            users.add(inv.getArgument(1));
            return new LlmReply(goodExplanations(inv.getArgument(1)), 300, 200, 1500);
        });

        Res res = call("/api/match/runs/" + runId + "/explanations", me, null);

        assertThat(res.status()).isEqualTo(200);
        List<Map<String, Object>> list = res.list("explanations");
        assertThat(list).extracting(e -> e.get("resultId")).containsExactly(ids.get(1), ids.get(2), ids.get(3));
        assertThat(list).allSatisfy(e -> {
            assertThat(e).containsEntry("source", "LLM").containsEntry("summary", "니시키 시장을 함께 둘러볼 수 있어요.");
            assertThat((List<Map<String, Object>>) e.get("points")).isNotEmpty()
                    .allSatisfy(p -> assertThat(p).containsOnlyKeys("kind", "text"));
        });
        // 모집자가 바라는 속도(5)와 달라 맞춰볼 점이 들어간다
        assertThat((List<Map<String, Object>>) list.get(0).get("points")).anySatisfy(p -> assertThat(p).containsEntry("kind", "ADJUST"));
        // 한 번에 묶어 부르고, 점수·성별은 보내지 않는다
        assertThat(users).hasSize(1);
        assertThat(users.get(0)).contains("\"F1\"").doesNotContain("score").doesNotContain("FEMALE");
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE id = ?", runId);
        assertThat(run).containsEntry("prompt_tokens", 300).containsEntry("completion_tokens", 200).containsEntry("llm_success", true);

        Res again = call("/api/match/runs/" + runId + "/explanations", me, Map.of("resultIds", List.of(ids.get(1))));
        assertThat(again.list("explanations")).singleElement().satisfies(e -> assertThat(e).containsEntry("source", "LLM"));
        verify(llm, times(1)).call(anyString(), anyString(), anyDouble(), any(Duration.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 검증에_걸린_설명과_LLM_실패와_4위_아래는_템플릿을_준다() {
        User me = traveler(3, "FOOD");
        List<Integer> ids = searchFour(me);
        int runId = ids.get(0);
        // 근거에 없는 숫자와 금지어를 쓴 설명
        llmAnswers("{\"explanations\":[{\"postId\":0,\"summary\":\"성공 확률 90%예요\",\"points\":[]}]}");

        Res res = call("/api/match/runs/" + runId + "/explanations", me, Map.of("resultIds", List.of(ids.get(1), ids.get(4))));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.list("explanations")).extracting(e -> e.get("resultId")).containsExactly(ids.get(1), ids.get(4));
        assertThat(res.list("explanations")).allSatisfy(e -> {
            assertThat(e).containsEntry("source", "TEMPLATE");
            assertThat(e.get("summary")).isNull();
            assertThat((List<Map<String, Object>>) e.get("points")).isNotEmpty();
        });
        assertThat((List<Map<String, Object>>) res.list("explanations").get(0).get("points"))
                .anySatisfy(p -> assertThat(p).containsEntry("kind", "ADJUST")
                        .containsEntry("text", "모집자가 바라는 여행 속도와 차이가 있어요. 쉬는 시간을 미리 정해 보세요."));
        assertThat(jdbc.queryForObject("SELECT llm_success FROM match_runs WHERE id = ?", Boolean.class, runId)).isFalse();

        // LLM 이 실패해도 200 과 템플릿이다
        reset(llm);
        when(llm.call(anyString(), anyString(), anyDouble(), any(Duration.class)))
                .thenThrow(new LlmException("시간 초과", 8000, null));
        Res failed = call("/api/match/runs/" + runId + "/explanations", me, Map.of("resultIds", List.of(ids.get(2))));
        assertThat(failed.status()).isEqualTo(200);
        assertThat(failed.list("explanations")).singleElement().satisfies(e -> assertThat(e).containsEntry("source", "TEMPLATE"));

        // 4위만 고르면 LLM 을 부르지 않는다
        reset(llm);
        Res fourth = call("/api/match/runs/" + runId + "/explanations", me, Map.of("resultIds", List.of(ids.get(4))));
        assertThat(fourth.list("explanations")).singleElement().satisfies(e -> assertThat(e).containsEntry("source", "TEMPLATE"));
        verify(llm, never()).call(anyString(), anyString(), anyDouble(), any(Duration.class));
    }

    @Test
    void 남의_검색과_없는_검색은_설명하지_않는다() {
        User me = traveler(3, "FOOD");
        List<Integer> ids = searchFour(me);
        User other = traveler(3, "FOOD");

        assertThat(call("/api/match/runs/" + ids.get(0) + "/explanations", other, null).code()).isEqualTo("FORBIDDEN");
        assertThat(call("/api/match/runs/999999999/explanations", me, null).code()).isEqualTo("MATCH_RUN_NOT_FOUND");
        verify(llm, never()).call(anyString(), anyString(), anyDouble(), any(Duration.class));
    }
}
