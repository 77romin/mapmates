package com.ssafy.mapmates.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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

/** 실제 서버와 MySQL(mapmates3_test) 로 검색·추천을 확인한다 (E2). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MatchApiTest {
    private static final String PASSWORD = "Trip2026!";
    // 2027-03-10 도쿄 하루 (UTC 로는 3월 9일 15시 ~ 10일 15시)
    private static final String DAY_START = "2027-03-10T00:00:00+09:00";
    private static final String DAY_END = "2027-03-11T00:00:00+09:00";

    @Value("${local.server.port}")
    int port;
    @Autowired
    JdbcTemplate jdbc;

    RestClient client;
    /** 이 테스트만 쓰는 나라 코드. 후보는 나라로 읽으니, 코드가 겹치지 않으면 다른 글이 섞이지 않는다 */
    String home;
    int attractionJp;
    int attractionFr;

    record Res(int status, Map<String, Object> body) {
        String code() {
            return (String) body.get("code");
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results() {
            return (List<Map<String, Object>>) body.get("results");
        }

        List<Object> postIds() {
            return results().stream().map(r -> r.get("postId")).toList();
        }
    }

    record User(int id, String token, String nickname) {
    }

    @BeforeEach
    void setUp() {
        client = RestClient.create("http://localhost:" + port);
        // 모집 중인 글을 통째로 닫지 않는다. 같은 테스트 DB 를 쓰는 다른 실행의 글까지 닫히고,
        // 닫은 뒤에 그쪽이 만든 글은 후보로 섞이기 때문이다. 대신 테스트마다 아무도 안 쓰는 나라 코드를 쓴다
        home = uniqueCountryCode();
        attractionJp = insert("INSERT INTO attractions (title, country_code, first_image1) VALUES ('니시키 시장', ?, 'https://example.com/nishiki.jpg')", home);
        attractionFr = insert("INSERT INTO attractions (title, country_code) VALUES ('루브르 박물관', ?)", uniqueCountryCode());
    }

    // ---- 도우미 ----

    @SuppressWarnings("unchecked")
    Res call(String path, User user, Object body) {
        RestClient.RequestBodySpec spec = client.method(HttpMethod.POST).uri(path);
        if (user != null) spec.header("Authorization", "Bearer " + user.token());
        if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> new Res(res.getStatusCode().value(), res.bodyTo(Map.class)));
    }

    /** 실제 나라 코드(영문 두 글자)와도, 다른 테스트와도 겹치지 않는 두 글자. 한글 두 글자라 경우가 1억 가지가 넘는다 */
    static String uniqueCountryCode() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return new String(new char[] { (char) random.nextInt(0xAC00, 0xD7A4), (char) random.nextInt(0xAC00, 0xD7A4) });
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
        String email = id + "@example.com";
        List<Map<String, Object>> agreements = List.of(Map.of("code", "TERMS", "agreed", true),
                Map.of("code", "PRIVACY", "agreed", true), Map.of("code", "AGE14", "agreed", true),
                Map.of("code", "MARKETING", "agreed", false));
        Map<?, ?> joined = client.post().uri("/api/auth/join").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD, "nickname", "t" + id, "agreements", agreements))
                .retrieve().body(Map.class);
        Map<?, ?> login = client.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", PASSWORD)).retrieve().body(Map.class);
        return new User((Integer) joined.get("memberId"), (String) login.get("token"), "t" + id);
    }

    /** 여행 성향까지 저장한 회원. */
    User traveler(int pace, String gender, String... interests) {
        User user = join();
        jdbc.update("UPDATE members SET pace = ?, gender = ?, interests = CAST(? AS JSON) WHERE id = ?", pace, gender,
                "[\"" + String.join("\",\"", interests) + "\"]", user.id());
        return user;
    }

    /** 도쿄 3월 10일 11~13시 공개 일정 하나가 있는 모집글. 모집글 ID 를 준다. */
    int post(User host, String title) {
        return post(host, title, attractionJp, "2027-03-10 02:00:00", "2027-03-10 04:00:00", 30000, true);
    }

    int post(User host, String title, int attractionNo, String startUtc, String endUtc, int cost, boolean costKnown) {
        int planId = insert("INSERT INTO plans (member_id, title, time_zone) VALUES (?, '여행', 'Asia/Tokyo')", host.id());
        insert("INSERT INTO plan_items (plan_id, attraction_no, cost, cost_known, start_at_utc, end_at_utc, is_public, is_open) "
                + "VALUES (?, ?, ?, ?, ?, ?, 1, 1)", planId, attractionNo, cost, costKnown, startUtc, endUtc);
        return insert("INSERT INTO mate_posts (plan_id, member_id, title, category) VALUES (?, ?, ?, 'FOOD')", planId, host.id(), title);
    }

    int itemOf(int postId) {
        return jdbc.queryForObject("SELECT pi.id FROM plan_items pi JOIN mate_posts p ON p.plan_id = pi.plan_id WHERE p.id = ?",
                Integer.class, postId);
    }

    Map<String, Object> criteria() {
        Map<String, Object> c = new HashMap<>();
        c.put("destinations", List.of(Map.of("countryCode", home)));
        c.put("availableWindows", List.of(Map.of("start", DAY_START, "end", DAY_END, "timeZone", "Asia/Tokyo")));
        c.put("hardConstraints", new HashMap<String, Object>());
        c.put("softPreferences", new HashMap<String, Object>());
        c.put("unresolvedFields", List.of());
        c.put("confirmed", true);
        return c;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> hard(Map<String, Object> criteria) {
        return (Map<String, Object>) criteria.get("hardConstraints");
    }

    /** 점수를 낼 만큼 선호를 채운 조건: 최대 예산 5만 원(선호 예산의 기본값이 된다)과 선호 관심사. */
    Map<String, Object> criteriaWith(String... interests) {
        Map<String, Object> c = criteria();
        hard(c).put("maxBudgetKrw", 50000);
        c.put("softPreferences", Map.of("preferredInterests", List.of(interests)));
        return c;
    }

    void prefer(int postId, String softPreferencesJson) {
        jdbc.update("UPDATE mate_posts SET soft_preferences = CAST(? AS JSON) WHERE id = ?", softPreferencesJson, postId);
    }

    Res search(User user, Map<String, Object> criteria) {
        return call("/api/match/runs", user, Map.of("criteria", criteria));
    }

    // ---- 검색 ----

    @Test
    @SuppressWarnings("unchecked")
    void 조건에_맞는_모집글을_취향이_가까운_순서로_추천하고_기록한다() {
        User me = traveler(3, "FEMALE", "FOOD", "CAFE");
        User close = traveler(3, "FEMALE", "FOOD", "CAFE");
        User far = traveler(5, "MALE", "NIGHTLIFE");
        int closePost = post(close, "니시키 시장 점심 동행");
        int farPost = post(far, "밤 문화 동행");
        prefer(closePost, "{\"preferredInterests\": [\"FOOD\"]}");
        prefer(farPost, "{\"preferredInterests\": [\"NIGHTLIFE\"]}");

        Res res = search(me, criteriaWith("FOOD", "CAFE"));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.body()).containsEntry("algorithmCode", "E3").containsEntry("candidateCount", 2).containsEntry("eligibleCount", 2);
        assertThat(res.postIds()).containsExactly(closePost, farPost);

        Map<String, Object> top = res.results().get(0);
        assertThat(top).containsEntry("rank", 1).containsEntry("title", "니시키 시장 점심 동행")
                .containsEntry("category", "FOOD").containsEntry("coverImageUrl", "https://example.com/nishiki.jpg").containsEntry("matchedMinutes", 120)
                .containsEntry("estimatedCostKrw", 30000).containsEntry("hardPassText", "요청한 지역·날짜·예산 조건을 모두 충족해요.");
        assertThat((List<Integer>) top.get("matchedPlanItemIds")).containsExactly(itemOf(closePost));
        assertThat((Map<String, Object>) top.get("host")).containsEntry("memberId", close.id()).containsEntry("nickname", close.nickname())
                .containsEntry("grade", "BEGINNER");
        double topScore = ((Number) top.get("scoreFinal")).doubleValue();
        double secondScore = ((Number) res.results().get(1).get("scoreFinal")).doubleValue();
        assertThat(topScore).isBetween(0.0, 1.0).isGreaterThan(secondScore);

        Map<String, Object> item = ((List<Map<String, Object>>) top.get("matchedItems")).get(0);
        assertThat(item).containsEntry("placeName", "니시키 시장").containsEntry("startAt", "2027-03-10T11:00+09:00")
                .containsEntry("endAt", "2027-03-10T13:00+09:00").containsEntry("timeZone", "Asia/Tokyo");
        List<Map<String, Object>> evidence = (List<Map<String, Object>>) top.get("evidence");
        assertThat(evidence).isNotEmpty().allSatisfy(e -> assertThat(e).containsKeys("factor", "direction", "reasonCode", "safeFacts"));
        assertThat(evidence).anySatisfy(e -> assertThat(e).containsEntry("factor", "PACE").containsEntry("reasonCode", "PACE_MATCH"));

        // 실행과 결과가 남는다
        int runId = (Integer) res.body().get("runId");
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE id = ?", runId);
        assertThat(run).containsEntry("member_id", me.id()).containsEntry("algorithm_code", "E3_RECIPROCAL")
                .containsEntry("candidate_count", 2).containsEntry("eligible_count", 2).containsEntry("result_count", 2);
        assertThat(run.get("query_text")).isNull();
        assertThat(run.get("criteria").toString()).contains("\"" + home + "\"");
        Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM match_results WHERE id = ?", top.get("resultId"));
        assertThat(saved).containsEntry("run_id", runId).containsEntry("post_id", closePost).containsEntry("rank_no", 1);
        assertThat(saved.get("evidence").toString()).contains("PACE_MATCH");
        assertThat(((Number) saved.get("score_final")).doubleValue()).isCloseTo(topScore, org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void 다른_나라_기간_밖_내_글_마감된_글은_추천하지_않는다() {
        User me = traveler(3, "FEMALE", "FOOD");
        User host = traveler(3, "FEMALE", "FOOD");
        int ok = post(host, "맞는 글");
        post(traveler(3, "FEMALE", "FOOD"), "파리 글", attractionFr, "2027-03-10 02:00:00", "2027-03-10 04:00:00", 0, true);
        int otherDay = post(traveler(3, "FEMALE", "FOOD"), "다음 날 글", attractionJp, "2027-03-11 02:00:00", "2027-03-11 04:00:00", 0, true);
        post(me, "내 글");
        int closed = post(traveler(3, "FEMALE", "FOOD"), "마감된 글");
        jdbc.update("UPDATE mate_posts SET status = 'CLOSED' WHERE id = ?", closed);

        Res res = search(me, criteria());

        assertThat(res.postIds()).containsExactly(ok);
        // 같은 나라의 모집 중인 남의 글만 후보로 읽는다: 맞는 글, 다음 날 글
        assertThat(res.body()).containsEntry("candidateCount", 2).containsEntry("eligibleCount", 1);
        assertThat(otherDay).isPositive();
    }

    @Test
    void 차단한_사이와_이미_요청한_글과_이미_찬_일정은_추천하지_않는다() {
        User me = traveler(3, "FEMALE", "FOOD");
        User blocked = traveler(3, "FEMALE", "FOOD");
        User blocker = traveler(3, "FEMALE", "FOOD");
        post(blocked, "내가 차단한 사람의 글");
        post(blocker, "나를 차단한 사람의 글");
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", me.id(), blocked.id());
        jdbc.update("INSERT INTO member_blocks (blocker_id, blocked_id) VALUES (?, ?)", blocker.id(), me.id());

        int applied = post(traveler(3, "FEMALE", "FOOD"), "이미 요청한 글");
        insert("INSERT INTO mate_applications (post_id, member_id) VALUES (?, ?)", applied, me.id());

        int taken = post(traveler(3, "FEMALE", "FOOD"), "다른 사람과 확정된 글");
        int accepted = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", taken, join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", accepted, itemOf(taken));

        int ok = post(traveler(3, "FEMALE", "FOOD"), "맞는 글");

        assertThat(search(me, criteria()).postIds()).containsExactly(ok);
    }

    @Test
    void 확정_동행이_있어도_정원이_남은_일정은_추천한다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int room = post(traveler(3, "FEMALE", "FOOD"), "한 명 더 받는 글");
        jdbc.update("UPDATE plan_items SET max_mates = 2 WHERE id = ?", itemOf(room));
        int accepted = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", room, join().id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", accepted, itemOf(room));

        assertThat(search(me, criteria()).postIds()).containsExactly(room);
    }

    @Test
    void 내_확정_일정과_시간이_겹치는_글은_추천하지_않는다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int mine = post(traveler(3, "FEMALE", "FOOD"), "이미 확정된 내 동행");
        int accepted = insert("INSERT INTO mate_applications (post_id, member_id, status) VALUES (?, ?, 'ACCEPTED')", mine, me.id());
        jdbc.update("INSERT INTO mate_application_items (application_id, plan_item_id) VALUES (?, ?)", accepted, itemOf(mine));
        post(traveler(3, "FEMALE", "FOOD"), "같은 시간 글");
        int later = post(traveler(3, "FEMALE", "FOOD"), "오후 글", attractionJp, "2027-03-10 06:00:00", "2027-03-10 08:00:00", 0, true);

        assertThat(search(me, criteria()).postIds()).containsExactly(later);
    }

    @Test
    void 성별_조건이_있으면_성별을_밝히지_않은_모집자는_거른다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int female = post(traveler(3, "FEMALE", "FOOD"), "여성 모집자");
        post(traveler(3, "MALE", "FOOD"), "남성 모집자");
        post(traveler(3, null, "FOOD"), "밝히지 않은 모집자");
        Map<String, Object> criteria = criteria();
        hard(criteria).put("allowedPartnerGenders", List.of("FEMALE"));

        Res res = search(me, criteria);

        assertThat(res.postIds()).containsExactly(female);
        assertThat(res.results().get(0)).containsEntry("hardPassText", "요청한 지역·날짜·성별 조건을 모두 충족해요.");
    }

    @Test
    void 최대_예산이_있으면_넘는_글과_비용을_모르는_글은_거른다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int cheap = post(traveler(3, "FEMALE", "FOOD"), "3만 원 글");
        post(traveler(3, "FEMALE", "FOOD"), "8만 원 글", attractionJp, "2027-03-10 02:00:00", "2027-03-10 04:00:00", 80000, true);
        post(traveler(3, "FEMALE", "FOOD"), "비용 모름 글", attractionJp, "2027-03-10 02:00:00", "2027-03-10 04:00:00", 0, false);
        Map<String, Object> criteria = criteria();
        hard(criteria).put("maxBudgetKrw", 50000);

        assertThat(search(me, criteria).postIds()).containsExactly(cheap);
    }

    @Test
    void 모집글의_조건에_내가_맞지_않으면_추천하지_않는다() {
        User me = traveler(3, "MALE", "FOOD");
        int womenOnly = post(traveler(3, "FEMALE", "FOOD"), "여성만 모집");
        jdbc.update("UPDATE mate_posts SET preferred_gender = 'FEMALE' WHERE id = ?", womenOnly);
        int open = post(traveler(3, "FEMALE", "FOOD"), "누구나");

        assertThat(search(me, criteria()).postIds()).containsExactly(open);
    }

    @Test
    void 모집글의_선호_조건이_점수에_반영되고_잘못된_값은_무시한다() {
        User me = traveler(1, "FEMALE", "RELAXATION");
        int wantsFast = post(traveler(3, "FEMALE", "RELAXATION"), "빠른 사람 선호");
        prefer(wantsFast, "{\"preferredPace\": 5, \"preferredInterests\": [\"ACTIVITY\"]}");
        // 속도 99 와 모르는 관심사, 시각이 아닌 값은 버리고 읽을 수 있는 관심사만 쓴다
        int partlyBroken = post(traveler(3, "FEMALE", "RELAXATION"), "값이 일부 잘못된 글");
        prefer(partlyBroken, "{\"preferredPace\": 99, \"preferredInterests\": [\"RELAXATION\", \"XXX\"], \"preferredStartTime\": \"아침\"}");

        Res res = search(me, criteriaWith("RELAXATION"));

        assertThat(res.status()).isEqualTo(200);
        // 나와 맞지 않는 선호를 건 글이 아래로 간다
        assertThat(res.postIds()).containsExactly(partlyBroken, wantsFast);
        assertThat(res.results()).allSatisfy(r -> assertThat(r.get("scoreFinal")).isNotNull());
    }

    @Test
    void 비교할_정보가_모자라면_점수_없이_추천한다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int post = post(traveler(3, "FEMALE", "FOOD"), "선호를 적지 않은 글");

        // 예산도 선호 관심사도 없는 조건: 비교할 수 있는 항목이 여행 속도 하나뿐이다
        Res res = search(me, criteria());

        assertThat(res.postIds()).containsExactly(post);
        assertThat(res.results().get(0).get("scoreFinal")).isNull();
        assertThat(jdbc.queryForMap("SELECT score_final FROM match_results WHERE id = ?", res.results().get(0).get("resultId"))
                .get("score_final")).isNull();
    }

    @Test
    void 후보가_없으면_빈_결과를_주고_실행은_남긴다() {
        User me = traveler(3, "FEMALE", "FOOD");

        Res res = search(me, criteria());

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.results()).isEmpty();
        assertThat(res.body()).containsEntry("candidateCount", 0).containsEntry("eligibleCount", 0);
        assertThat(jdbc.queryForObject("SELECT result_count FROM match_runs WHERE id = ?", Integer.class, res.body().get("runId"))).isZero();
    }

    @Test
    void size_만큼만_돌려준다() {
        User me = traveler(3, "FEMALE", "FOOD");
        for (int i = 0; i < 3; i++) post(traveler(3, "FEMALE", "FOOD"), "글 " + i);

        Res res = call("/api/match/runs", me, Map.of("criteria", criteria(), "size", 2));

        assertThat(res.results()).hasSize(2);
        assertThat(res.body()).containsEntry("eligibleCount", 3);
        assertThat(call("/api/match/runs", me, Map.of("criteria", criteria(), "size", 51)).status()).isEqualTo(400);
    }

    // ---- 요청 검증 ----

    @Test
    void 여행_성향이_없으면_검색할_수_없다() {
        User me = join();

        Res res = search(me, criteria());

        assertThat(res.status()).isEqualTo(409);
        assertThat(res.code()).isEqualTo("TRAVEL_PROFILE_REQUIRED");
        assertThat(call("/api/match/runs", null, Map.of("criteria", criteria())).code()).isEqualTo("LOGIN_REQUIRED");
    }

    @Test
    void 확인하지_않았거나_정하지_않은_조건이_남으면_400이다() {
        User me = traveler(3, "FEMALE", "FOOD");

        Map<String, Object> unconfirmed = criteria();
        unconfirmed.put("confirmed", false);
        assertThat(search(me, unconfirmed).code()).isEqualTo("MATCH_CRITERIA_UNCONFIRMED");

        Map<String, Object> unresolved = criteria();
        unresolved.put("unresolvedFields", List.of("dates"));
        Res res = search(me, unresolved);
        assertThat(res.status()).isEqualTo(400);
        assertThat(res.code()).isEqualTo("MATCH_CRITERIA_UNCONFIRMED");
    }

    @Test
    void 범위_밖이거나_빠진_값은_400이다() {
        User me = traveler(3, "FEMALE", "FOOD");

        Map<String, Object> noPlace = criteria();
        noPlace.put("destinations", List.of());
        assertThat(search(me, noPlace).status()).isEqualTo(400);

        Map<String, Object> noWindow = criteria();
        noWindow.put("availableWindows", List.of());
        assertThat(search(me, noWindow).status()).isEqualTo(400);

        Map<String, Object> reversed = criteria();
        reversed.put("availableWindows", List.of(Map.of("start", DAY_END, "end", DAY_START)));
        assertThat(search(me, reversed).code()).isEqualTo("INVALID_REQUEST");

        Map<String, Object> badZone = criteria();
        badZone.put("availableWindows", List.of(Map.of("start", DAY_START, "end", DAY_END, "timeZone", "Mars/Olympus")));
        assertThat(search(me, badZone).code()).isEqualTo("INVALID_REQUEST");

        Map<String, Object> badPace = criteria();
        badPace.put("softPreferences", Map.of("preferredPace", 9));
        assertThat(search(me, badPace).status()).isEqualTo(400);

        Map<String, Object> badBudget = criteria();
        badBudget.put("softPreferences", Map.of("preferredBudget", Map.of("minKrw", 50000, "maxKrw", 10000)));
        assertThat(search(me, badBudget).code()).isEqualTo("INVALID_REQUEST");

        Map<String, Object> badGender = criteria();
        hard(badGender).put("allowedPartnerGenders", List.of("ROBOT"));
        assertThat(search(me, badGender).status()).isEqualTo(400);

        assertThat(call("/api/match/runs", me, Map.of("size", 10)).status()).isEqualTo(400);
    }

    // ---- 문장으로 시작한 실행 (E1 의 runId) ----

    @Test
    void 내_실행에_결과를_채우고_다시_검색하면_새_실행을_만든다() {
        User me = traveler(3, "FEMALE", "FOOD");
        post(traveler(3, "FEMALE", "FOOD"), "맞는 글");
        int runId = insert("INSERT INTO match_runs (member_id, query_text) VALUES (?, '3월 10일 교토 동행 구해요')", me.id());

        Res first = call("/api/match/runs", me, Map.of("runId", runId, "criteria", criteria()));

        assertThat(first.body()).containsEntry("runId", runId);
        Map<String, Object> run = jdbc.queryForMap("SELECT * FROM match_runs WHERE id = ?", runId);
        assertThat(run).containsEntry("query_text", "3월 10일 교토 동행 구해요").containsEntry("result_count", 1);

        Res second = call("/api/match/runs", me, Map.of("runId", runId, "criteria", criteria()));

        int newRunId = (Integer) second.body().get("runId");
        assertThat(newRunId).isNotEqualTo(runId);
        assertThat(jdbc.queryForObject("SELECT query_text FROM match_runs WHERE id = ?", String.class, newRunId))
                .isEqualTo("3월 10일 교토 동행 구해요");
        // 앞 실행의 결과는 그대로 남는다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM match_results WHERE run_id = ?", Integer.class, runId)).isEqualTo(1);
    }

    @Test
    void 남의_실행이나_없는_실행으로는_검색할_수_없다() {
        User me = traveler(3, "FEMALE", "FOOD");
        int others = insert("INSERT INTO match_runs (member_id, query_text) VALUES (?, '남의 검색')", join().id());

        Res forbidden = call("/api/match/runs", me, Map.of("runId", others, "criteria", criteria()));
        assertThat(forbidden.status()).isEqualTo(403);
        assertThat(forbidden.code()).isEqualTo("FORBIDDEN");

        Res missing = call("/api/match/runs", me, Map.of("runId", 999_999_999, "criteria", criteria()));
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.code()).isEqualTo("MATCH_RUN_NOT_FOUND");
    }
}
