package com.ssafy.mapmates.overseas;

import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 해외 여행지에 필요한 테이블과 컬럼을 서버 시작 시 한 번 준비한다.
 * 이미 예전 schema.sql 로 만든 DB 에서도 SQL 을 따로 돌리지 않고 해외 기능을 쓸 수 있게 하기 위함이다.
 * - countries, cities 테이블을 만들고 기본 국가·도시를 넣는다. (이미 있으면 건너뛴다)
 * - contenttypes 가 비어 있으면 관광공사 콘텐츠 타입 8개를 넣는다. (해외 관광지가 외래키로 참조한다)
 * - attractions 에 country_code, city_id, source, external_id, title_en 컬럼이 없으면 추가한다.
 * - 이미 저장된 해외 사진 주소 중 위키미디어가 거절하는 썸네일 크기를 허용된 크기로 고친다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OverseasSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;

    /** {국가코드, 한글명, 영문명} */
    static final List<String[]> COUNTRIES = List.of(
            new String[] { "KR", "대한민국", "South Korea" },
            new String[] { "JP", "일본", "Japan" },
            new String[] { "TW", "대만", "Taiwan" },
            new String[] { "VN", "베트남", "Vietnam" },
            new String[] { "TH", "태국", "Thailand" },
            new String[] { "SG", "싱가포르", "Singapore" },
            new String[] { "FR", "프랑스", "France" },
            new String[] { "GB", "영국", "United Kingdom" },
            new String[] { "IT", "이탈리아", "Italy" },
            new String[] { "ES", "스페인", "Spain" },
            new String[] { "US", "미국", "United States" });

    /** {국가코드, 한글명, 영문명, 위도, 경도, 수집 반경(km), 시간대}. 한국 여행객이 많이 찾는 도시부터 시작한다. */
    static final List<Object[]> CITIES = List.of(
            new Object[] { "JP", "도쿄", "Tokyo", 35.6812, 139.7671, 10, "Asia/Tokyo" },
            new Object[] { "JP", "오사카", "Osaka", 34.6937, 135.5023, 8, "Asia/Tokyo" },
            new Object[] { "JP", "교토", "Kyoto", 35.0116, 135.7681, 7, "Asia/Tokyo" },
            new Object[] { "JP", "후쿠오카", "Fukuoka", 33.5902, 130.4017, 7, "Asia/Tokyo" },
            new Object[] { "JP", "삿포로", "Sapporo", 43.0618, 141.3545, 7, "Asia/Tokyo" },
            new Object[] { "TW", "타이베이", "Taipei", 25.0330, 121.5654, 8, "Asia/Taipei" },
            new Object[] { "VN", "다낭", "Da Nang", 16.0544, 108.2022, 10, "Asia/Ho_Chi_Minh" },
            new Object[] { "VN", "하노이", "Hanoi", 21.0285, 105.8542, 8, "Asia/Ho_Chi_Minh" },
            new Object[] { "TH", "방콕", "Bangkok", 13.7563, 100.5018, 10, "Asia/Bangkok" },
            new Object[] { "SG", "싱가포르", "Singapore", 1.2903, 103.8520, 10, "Asia/Singapore" },
            new Object[] { "FR", "파리", "Paris", 48.8566, 2.3522, 8, "Europe/Paris" },
            new Object[] { "GB", "런던", "London", 51.5074, -0.1278, 10, "Europe/London" },
            new Object[] { "IT", "로마", "Rome", 41.9028, 12.4964, 8, "Europe/Rome" },
            new Object[] { "ES", "바르셀로나", "Barcelona", 41.3874, 2.1686, 7, "Europe/Madrid" },
            new Object[] { "US", "뉴욕", "New York", 40.7580, -73.9855, 10, "America/New_York" });

    /** 해외 관광지가 쓰는 콘텐츠 타입 (관광공사 코드와 같다). attractions 의 외래키 대상이라 비어 있으면 넣는다 */
    static final List<Object[]> CONTENT_TYPES = List.of(
            new Object[] { 12, "관광지" }, new Object[] { 14, "문화시설" }, new Object[] { 15, "축제공연행사" },
            new Object[] { 25, "여행코스" }, new Object[] { 28, "레포츠" }, new Object[] { 32, "숙박" },
            new Object[] { 38, "쇼핑" }, new Object[] { 39, "음식점" });

    @Override
    public void afterPropertiesSet() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        // schema.sql 로 막 만든 빈 DB 에서도 해외 수집이 외래키에 막히지 않도록 한다 (이미 있으면 그대로 둔다)
        for (Object[] t : CONTENT_TYPES) {
            jdbc.update("INSERT IGNORE INTO contenttypes (content_type_id, content_type_name) VALUES (?, ?)", t[0], t[1]);
        }
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS countries (
                    country_code CHAR(2) PRIMARY KEY COMMENT 'ISO 3166-1 alpha-2',
                    name_ko      VARCHAR(50) NOT NULL,
                    name_en      VARCHAR(80) NOT NULL,
                    sort_order   INT NOT NULL DEFAULT 0
                ) COMMENT='국가'""");
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS cities (
                    city_id      INT AUTO_INCREMENT PRIMARY KEY,
                    country_code CHAR(2) NOT NULL,
                    name_ko      VARCHAR(50) NOT NULL,
                    name_en      VARCHAR(80) NOT NULL,
                    latitude     DECIMAL(10,7) NOT NULL COMMENT '도시 중심 위도',
                    longitude    DECIMAL(10,7) NOT NULL COMMENT '도시 중심 경도',
                    radius_km    INT NOT NULL DEFAULT 8 COMMENT '관광지 수집 반경',
                    time_zone    VARCHAR(40) NOT NULL COMMENT 'IANA 시간대 (일출·일몰 현지 시각)',
                    sort_order   INT NOT NULL DEFAULT 0,
                    UNIQUE KEY uq_city (country_code, name_en),
                    CONSTRAINT fk_city_country FOREIGN KEY (country_code) REFERENCES countries (country_code)
                ) COMMENT='해외 도시'""");
        for (int i = 0; i < COUNTRIES.size(); i++) {
            String[] c = COUNTRIES.get(i);
            jdbc.update("INSERT IGNORE INTO countries (country_code, name_ko, name_en, sort_order) VALUES (?, ?, ?, ?)", c[0], c[1], c[2], i);
        }
        for (int i = 0; i < CITIES.size(); i++) {
            Object[] c = CITIES.get(i);
            jdbc.update("INSERT IGNORE INTO cities (country_code, name_ko, name_en, latitude, longitude, radius_km, time_zone, sort_order) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", c[0], c[1], c[2], c[3], c[4], c[5], c[6], i);
        }

        boolean changed = false;
        changed |= addColumn(jdbc, "country_code", "CHAR(2) NOT NULL DEFAULT 'KR'");
        changed |= addColumn(jdbc, "city_id", "INT NULL COMMENT '해외 도시 (국내는 NULL)'");
        changed |= addColumn(jdbc, "source", "VARCHAR(20) NOT NULL DEFAULT 'TOURAPI' COMMENT 'TOURAPI / OPENTRIPMAP'");
        changed |= addColumn(jdbc, "external_id", "VARCHAR(64) NULL COMMENT '원본 서비스의 장소 id (OpenTripMap xid)'");
        changed |= addColumn(jdbc, "title_en", "VARCHAR(500) NULL COMMENT '원어(영문) 이름'");
        if (changed) {
            // 위키 사진 주소는 200자를 넘는 경우가 많다
            jdbc.execute("ALTER TABLE attractions MODIFY first_image1 VARCHAR(500) NULL, MODIFY first_image2 VARCHAR(500) NULL");
            log.info("attractions 에 해외 여행지 컬럼 추가 완료");
        }
        if (addColumn(jdbc, "image_credit", "VARCHAR(300) NULL COMMENT '사진 출처 표기'")) {
            // 사진 검색(위키미디어 공용)이 추가되기 전에 사진 없이 확인만 한 해외 장소는 다음 보강 배치에서 다시 보게 한다
            if (tableExists(jdbc, "attraction_enrich_log")) {
                jdbc.update("DELETE l FROM attraction_enrich_log l JOIN attractions a ON a.no = l.attraction_no "
                        + "WHERE a.source = 'OPENTRIPMAP' AND l.image_found = 0");
            }
        }
        addIndex(jdbc, "uq_attr_source_ext", "UNIQUE KEY uq_attr_source_ext (source, external_id)");
        addIndex(jdbc, "idx_attr_country_city", "INDEX idx_attr_country_city (country_code, city_id, content_type_id)");
        fixImageWidths(jdbc);
    }

    /** 예전에 저장한 위키미디어 썸네일 주소를 허용된 크기로 고친다. 고칠 것이 없으면 아무것도 쓰지 않는다. */
    private void fixImageWidths(JdbcTemplate jdbc) {
        List<Object[]> fixes = new ArrayList<>();
        jdbc.query("SELECT no, first_image1 FROM attractions WHERE source = 'OPENTRIPMAP' AND first_image1 LIKE '%.wikimedia.org/%/thumb/%'", rs -> {
            String url = rs.getString("first_image1"), fixed = WikimediaImage.fixWidth(url);
            if (!fixed.equals(url)) fixes.add(new Object[] { fixed, rs.getInt("no") });
        });
        if (fixes.isEmpty()) return;
        jdbc.batchUpdate("UPDATE attractions SET first_image1 = ? WHERE no = ?", fixes);
        log.info("해외 관광지 사진 주소 {}건을 위키미디어 허용 크기로 수정", fixes.size());
    }

    private boolean tableExists(JdbcTemplate jdbc, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                Integer.class, name);
        return n != null && n > 0;
    }

    private void addIndex(JdbcTemplate jdbc, String name, String definition) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'attractions' AND INDEX_NAME = ?", Integer.class, name);
        if (n == null || n == 0) jdbc.execute("ALTER TABLE attractions ADD " + definition);
    }

    private boolean addColumn(JdbcTemplate jdbc, String column, String definition) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'attractions' AND COLUMN_NAME = ?", Integer.class, column);
        if (n != null && n > 0) return false;
        jdbc.execute("ALTER TABLE attractions ADD COLUMN " + column + " " + definition);
        return true;
    }
}
