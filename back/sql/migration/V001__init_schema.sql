-- 너랑 갈.지도 (MapMates) 스키마 v5.1 (ERD v5.1, 2026-12-15 기준)
-- 실행: mysql -u <user> -p <database> < sql/migration/V001__init_schema.sql
-- 규칙: 병합된 마이그레이션 파일은 고치지 않고 새 번호 파일을 추가한다. DROP TABLE 은 쓰지 않는다.
-- 시각 컬럼은 UTC 로 저장하고 이름에 _utc 를 붙인다.

-- ---------------------------------------------------------------------------
-- 회원
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS members (
    id                   INT AUTO_INCREMENT PRIMARY KEY,
    email                VARCHAR(100) NULL COMMENT '로그인 이메일. 카카오 가입자·탈퇴 회원은 NULL',
    password_hash        VARCHAR(200) NULL COMMENT 'PBKDF2 해시. 소셜 가입자는 NULL',
    nickname             VARCHAR(12)  NULL COMMENT '화면 표시 이름. 소셜 가입 마무리 전·탈퇴 회원은 NULL',
    role                 VARCHAR(10)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    profile_image_key    VARCHAR(200) NULL COMMENT '프로필 사진 파일 경로',
    about_me             VARCHAR(300) NULL,
    gender               VARCHAR(10)  NULL COMMENT 'FEMALE / MALE / OTHER',
    birth_year           SMALLINT     NULL,
    account_status       VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / SUSPENDED / WITHDRAWN',
    withdrawn_at_utc     DATETIME     NULL,
    -- 여행 성향 (A7)
    pace                 TINYINT      NULL COMMENT '여행 속도 1(느긋)~5(빠름)',
    interests            JSON         NULL COMMENT '관심사 코드 배열',
    preferred_start_time TIME         NULL,
    smoking              TINYINT(1)   NULL,
    -- 합계 (평가 공개 배치와 마일리지 적립이 갱신하는 캐시)
    review_count         INT          NOT NULL DEFAULT 0,
    avg_score            DECIMAL(5,2) NULL,
    adjusted_score       DECIMAL(5,2) NULL,
    grade                VARCHAR(20)  NOT NULL DEFAULT 'BEGINNER',
    total_mileage        INT          NOT NULL DEFAULT 0,
    created_at_utc       DATETIME     NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_member_email (email),
    UNIQUE KEY uq_member_nickname (nickname)
) COMMENT='회원';

CREATE TABLE IF NOT EXISTS social_accounts (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    member_id        INT          NOT NULL,
    provider         VARCHAR(10)  NOT NULL COMMENT 'GOOGLE / KAKAO',
    provider_user_id VARCHAR(100) NOT NULL,
    email            VARCHAR(100) NULL,
    connected_at_utc DATETIME     NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_social (provider, provider_user_id),
    INDEX idx_social_member (member_id),
    CONSTRAINT fk_social_member FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT='소셜 계정';

CREATE TABLE IF NOT EXISTS member_agreements (
    member_id      INT         NOT NULL,
    agreement_code VARCHAR(20) NOT NULL COMMENT 'TERMS / PRIVACY / AGE14 / MARKETING',
    agreed         TINYINT(1)  NOT NULL,
    terms_version  VARCHAR(20) NOT NULL,
    agreed_at_utc  DATETIME    NOT NULL DEFAULT (UTC_TIMESTAMP()),
    PRIMARY KEY (member_id, agreement_code),
    CONSTRAINT fk_agreement_member FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT='약관 동의';

CREATE TABLE IF NOT EXISTS member_blocks (
    blocker_id     INT      NOT NULL,
    blocked_id     INT      NOT NULL,
    created_at_utc DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    PRIMARY KEY (blocker_id, blocked_id),
    INDEX idx_block_blocked (blocked_id),
    CONSTRAINT fk_block_blocker FOREIGN KEY (blocker_id) REFERENCES members (id),
    CONSTRAINT fk_block_blocked FOREIGN KEY (blocked_id) REFERENCES members (id)
) COMMENT='차단';

-- ---------------------------------------------------------------------------
-- 지역·장소 (국내: 한국관광공사, 해외: OpenTripMap)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sidos (
    sido_code INT PRIMARY KEY,
    sido_name VARCHAR(20) NOT NULL
) COMMENT='시도';

CREATE TABLE IF NOT EXISTS guguns (
    sido_code  INT NOT NULL,
    gugun_code INT NOT NULL,
    gugun_name VARCHAR(20) NOT NULL,
    PRIMARY KEY (sido_code, gugun_code),
    CONSTRAINT fk_gugun_sido FOREIGN KEY (sido_code) REFERENCES sidos (sido_code)
) COMMENT='구군';

CREATE TABLE IF NOT EXISTS contenttypes (
    content_type_id   INT PRIMARY KEY,
    content_type_name VARCHAR(45) NOT NULL
) COMMENT='콘텐츠 타입';

CREATE TABLE IF NOT EXISTS countries (
    country_code CHAR(2) PRIMARY KEY COMMENT 'ISO 3166-1 alpha-2',
    name_ko      VARCHAR(50) NOT NULL,
    name_en      VARCHAR(80) NOT NULL,
    sort_order   INT NOT NULL DEFAULT 0
) COMMENT='국가';

CREATE TABLE IF NOT EXISTS cities (
    city_id      INT AUTO_INCREMENT PRIMARY KEY,
    country_code CHAR(2) NOT NULL,
    name_ko      VARCHAR(50) NOT NULL,
    name_en      VARCHAR(80) NOT NULL,
    latitude     DECIMAL(10,7) NOT NULL,
    longitude    DECIMAL(10,7) NOT NULL,
    radius_km    INT NOT NULL DEFAULT 8,
    time_zone    VARCHAR(40) NOT NULL COMMENT 'IANA 시간대',
    sort_order   INT NOT NULL DEFAULT 0,
    UNIQUE KEY uq_city (country_code, name_en),
    CONSTRAINT fk_city_country FOREIGN KEY (country_code) REFERENCES countries (country_code)
) COMMENT='해외 도시';

CREATE TABLE IF NOT EXISTS attractions (
    no              INT AUTO_INCREMENT PRIMARY KEY,
    content_id      INT NULL,
    title           VARCHAR(500) NOT NULL,
    content_type_id INT NULL,
    area_code       INT NULL,
    si_gun_gu_code  INT NULL,
    first_image1    VARCHAR(500) NULL,
    first_image2    VARCHAR(500) NULL,
    map_level       INT NULL,
    latitude        DECIMAL(20,17) NULL,
    longitude       DECIMAL(20,17) NULL,
    tel             VARCHAR(50) NULL,
    addr1           VARCHAR(200) NULL,
    addr2           VARCHAR(100) NULL,
    homepage        VARCHAR(1000) NULL,
    overview        VARCHAR(10000) NULL,
    country_code    CHAR(2) NOT NULL DEFAULT 'KR',
    city_id         INT NULL COMMENT '해외 도시 (국내는 NULL)',
    source          VARCHAR(20) NOT NULL DEFAULT 'TOURAPI' COMMENT 'TOURAPI / OPENTRIPMAP',
    external_id     VARCHAR(64) NULL,
    title_en        VARCHAR(500) NULL,
    image_credit    VARCHAR(300) NULL,
    UNIQUE KEY uq_attr_source_ext (source, external_id),
    INDEX idx_attr_country_city (country_code, city_id, content_type_id),
    INDEX idx_attr_area_type (area_code, si_gun_gu_code, content_type_id),
    INDEX idx_attr_latlng (latitude, longitude),
    INDEX idx_attr_title (title(50)),
    CONSTRAINT fk_attr_type FOREIGN KEY (content_type_id) REFERENCES contenttypes (content_type_id),
    CONSTRAINT fk_attr_sido FOREIGN KEY (area_code) REFERENCES sidos (sido_code)
) COMMENT='장소';

-- ---------------------------------------------------------------------------
-- 여행 일정
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS plans (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    member_id      INT NOT NULL COMMENT '작성자',
    title          VARCHAR(100) NOT NULL,
    start_date     DATE NULL COMMENT '여행지 현지 날짜',
    end_date       DATE NULL,
    budget         INT NOT NULL DEFAULT 0,
    memo           VARCHAR(1000) NULL,
    is_public      TINYINT(1) NOT NULL DEFAULT 0,
    city_id        INT NULL COMMENT '해외 도시',
    area_code      INT NULL COMMENT '국내 시도 (D43)',
    si_gun_gu_code INT NULL COMMENT '국내 구군 (D43)',
    time_zone      VARCHAR(40) NOT NULL DEFAULT 'Asia/Seoul',
    currency       CHAR(3) NOT NULL DEFAULT 'KRW',
    version        INT NOT NULL DEFAULT 0,
    created_at_utc DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    INDEX idx_plan_member (member_id),
    INDEX idx_plan_region (area_code, si_gun_gu_code),
    INDEX idx_plan_city (city_id),
    CONSTRAINT fk_plan_member FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_plan_city FOREIGN KEY (city_id) REFERENCES cities (city_id)
) COMMENT='여행 일정';

CREATE TABLE IF NOT EXISTS plan_items (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    plan_id       INT NOT NULL,
    day_no        INT NOT NULL DEFAULT 1,
    seq           INT NOT NULL DEFAULT 0,
    attraction_no INT NOT NULL,
    memo          VARCHAR(500) NULL,
    cost          INT NOT NULL DEFAULT 0 COMMENT '비용 (plans.currency)',
    cost_known    TINYINT(1) NOT NULL DEFAULT 0,
    start_at_utc  DATETIME NULL,
    end_at_utc    DATETIME NULL,
    time_zone     VARCHAR(40) NULL,
    activity_type VARCHAR(20) NULL,
    is_public     TINYINT(1) NOT NULL DEFAULT 0 COMMENT '모집글에 공개',
    is_open       TINYINT(1) NOT NULL DEFAULT 0 COMMENT '함께할 수 있고 아직 비어 있음. 항목마다 1명 (D45)',
    INDEX idx_item_plan (plan_id, day_no, seq),
    INDEX idx_item_time (start_at_utc, end_at_utc),
    CONSTRAINT fk_item_plan FOREIGN KEY (plan_id) REFERENCES plans (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_attr FOREIGN KEY (attraction_no) REFERENCES attractions (no)
) COMMENT='일정 항목';

CREATE TABLE IF NOT EXISTS plan_members (
    plan_id       INT NOT NULL,
    member_id     INT NOT NULL,
    role          VARCHAR(10) NOT NULL DEFAULT 'MATE' COMMENT 'OWNER / MATE',
    joined_at_utc DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    PRIMARY KEY (plan_id, member_id),
    CONSTRAINT fk_pm_plan FOREIGN KEY (plan_id) REFERENCES plans (id) ON DELETE CASCADE,
    CONSTRAINT fk_pm_member FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT='일정 공동 편집자';

-- ---------------------------------------------------------------------------
-- 동행 모집
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mate_posts (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    plan_id          INT NOT NULL,
    member_id        INT NOT NULL COMMENT '모집자',
    title            VARCHAR(100) NOT NULL,
    content          VARCHAR(2000) NULL,
    category         VARCHAR(20) NOT NULL COMMENT 'SEA / HIKING / FOOD / PHOTO / HISTORY / CITY / REST (D50)',
    purpose          VARCHAR(20) NULL COMMENT 'SIGHTSEEING / FOOD / PHOTOGRAPHY / ACTIVITY / TRANSPORT / OTHER',
    recruitment_mode VARCHAR(20) NULL,
    capacity         INT NOT NULL DEFAULT 1,
    deadline_at_utc  DATETIME NULL,
    preferred_gender VARCHAR(10) NULL,
    max_budget_krw   INT NULL,
    soft_preferences JSON NULL COMMENT '선호 속도·예산 범위·관심사·시작 시간 (D41)',
    open_chat_url    VARCHAR(300) NULL COMMENT '확정 동행자에게만 공개 (D27)',
    status           VARCHAR(10) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN / CLOSED / ENDED',
    created_at_utc   DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_post_plan (plan_id),
    INDEX idx_post_status (status, created_at_utc),
    INDEX idx_post_member (member_id),
    CONSTRAINT fk_post_plan FOREIGN KEY (plan_id) REFERENCES plans (id),
    CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT='동행 모집글';

CREATE TABLE IF NOT EXISTS mate_post_comments (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    post_id        INT NOT NULL,
    member_id      INT NOT NULL,
    parent_id      INT NULL COMMENT 'NULL = 댓글, 값 = 답글 (1단계)',
    content        VARCHAR(1000) NOT NULL,
    created_at_utc DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    updated_at_utc DATETIME NULL,
    deleted_at_utc DATETIME NULL,
    INDEX idx_comment_post (post_id, id),
    CONSTRAINT fk_comment_post FOREIGN KEY (post_id) REFERENCES mate_posts (id),
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_id) REFERENCES mate_post_comments (id)
) COMMENT='모집글 댓글';

-- ---------------------------------------------------------------------------
-- AI 매칭
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS match_runs (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    member_id         INT NOT NULL,
    query_text        VARCHAR(1000) NULL,
    criteria          JSON NULL,
    algorithm_code    VARCHAR(20) NULL COMMENT 'E0_FILTER_ONLY / E1_LEGACY_COSINE / E2_UNILATERAL / E3_RECIPROCAL',
    algorithm_version VARCHAR(20) NULL,
    policy_version    VARCHAR(20) NULL,
    candidate_count   INT NULL,
    eligible_count    INT NULL,
    result_count      INT NULL,
    prompt_tokens     INT NULL,
    completion_tokens INT NULL,
    llm_latency_ms    INT NULL,
    llm_success       TINYINT(1) NULL,
    created_at_utc    DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    INDEX idx_run_member (member_id, id),
    CONSTRAINT fk_run_member FOREIGN KEY (member_id) REFERENCES members (id)
) COMMENT='매칭 실행';

CREATE TABLE IF NOT EXISTS match_results (
    id                    INT AUTO_INCREMENT PRIMARY KEY,
    run_id                INT NOT NULL,
    post_id               INT NOT NULL,
    rank_no               INT NOT NULL,
    score_ab              DECIMAL(6,4) NULL,
    score_ba              DECIMAL(6,4) NULL,
    score_final           DECIMAL(6,4) NULL,
    coverage_ab           DECIMAL(5,4) NULL,
    coverage_ba           DECIMAL(5,4) NULL,
    matched_plan_item_ids JSON NULL,
    evidence              JSON NULL,
    clicked               TINYINT(1) NOT NULL DEFAULT 0,
    applied               TINYINT(1) NOT NULL DEFAULT 0,
    UNIQUE KEY uq_result_run_post (run_id, post_id),
    INDEX idx_result_post (post_id),
    CONSTRAINT fk_result_run FOREIGN KEY (run_id) REFERENCES match_runs (id),
    CONSTRAINT fk_result_post FOREIGN KEY (post_id) REFERENCES mate_posts (id)
) COMMENT='추천 결과';

-- ---------------------------------------------------------------------------
-- 동행 요청 · 확정 동행 (ACCEPTED 요청이 확정 동행이다, D23)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mate_applications (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    post_id           INT NOT NULL,
    member_id         INT NOT NULL COMMENT '요청한 회원',
    match_result_id   INT NULL,
    message           VARCHAR(500) NULL,
    status            VARCHAR(15) NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING / ACCEPTED / REJECTED / CANCELED / EXPIRED / COMPLETED / NOT_COMPLETED',
    is_active         TINYINT(1) NULL DEFAULT 1 COMMENT '진행 중이면 1, 끝나면 NULL (활성 요청만 UNIQUE)',
    host_done         TINYINT(1) NOT NULL DEFAULT 0,
    mate_done         TINYINT(1) NOT NULL DEFAULT 0,
    first_done_at_utc DATETIME NULL,
    completed_at_utc  DATETIME NULL,
    decided_at_utc    DATETIME NULL,
    created_at_utc    DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_application_active (post_id, member_id, is_active),
    INDEX idx_application_member (member_id, status),
    INDEX idx_application_post (post_id, status),
    CONSTRAINT fk_application_post FOREIGN KEY (post_id) REFERENCES mate_posts (id),
    CONSTRAINT fk_application_member FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_application_result FOREIGN KEY (match_result_id) REFERENCES match_results (id)
) COMMENT='동행 요청·확정 동행';

CREATE TABLE IF NOT EXISTS mate_application_items (
    application_id INT NOT NULL,
    plan_item_id   INT NOT NULL,
    PRIMARY KEY (application_id, plan_item_id),
    INDEX idx_app_item_item (plan_item_id),
    CONSTRAINT fk_app_item_application FOREIGN KEY (application_id) REFERENCES mate_applications (id),
    CONSTRAINT fk_app_item_item FOREIGN KEY (plan_item_id) REFERENCES plan_items (id)
) COMMENT='요청에서 고른 일정';

-- ---------------------------------------------------------------------------
-- 평가 · 마일리지 · 신고
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reviews (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    application_id   INT NOT NULL,
    reviewer_id      INT NOT NULL,
    reviewee_id      INT NOT NULL,
    promise_score    TINYINT NOT NULL COMMENT '약속 1~5 (가중 30)',
    manner_score     TINYINT NOT NULL COMMENT '매너 1~5 (가중 30)',
    comm_score       TINYINT NOT NULL COMMENT '소통 1~5 (가중 20)',
    engagement_score TINYINT NOT NULL COMMENT '참여 1~5 (가중 10)',
    again_score      TINYINT NOT NULL COMMENT '재동행 1~5 (가중 10)',
    score            TINYINT UNSIGNED NOT NULL COMMENT '0~100',
    comment          VARCHAR(300) NULL,
    status           VARCHAR(10) NOT NULL DEFAULT 'VISIBLE' COMMENT 'VISIBLE / HIDDEN',
    published_at_utc DATETIME NULL,
    created_at_utc   DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_review (application_id, reviewer_id),
    INDEX idx_review_reviewee (reviewee_id, status),
    CONSTRAINT fk_review_application FOREIGN KEY (application_id) REFERENCES mate_applications (id),
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES members (id),
    CONSTRAINT fk_review_reviewee FOREIGN KEY (reviewee_id) REFERENCES members (id)
) COMMENT='동행 평가';

CREATE TABLE IF NOT EXISTS mileage_ledger (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    member_id       INT NOT NULL,
    application_id  INT NULL,
    event_type      VARCHAR(20) NOT NULL COMMENT 'EARN / CORRECTION',
    amount          INT NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    reason          VARCHAR(200) NULL COMMENT '정정 이유 (D59)',
    created_at_utc  DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    UNIQUE KEY uq_mileage_key (idempotency_key),
    INDEX idx_mileage_member (member_id, id),
    CONSTRAINT fk_mileage_member FOREIGN KEY (member_id) REFERENCES members (id),
    CONSTRAINT fk_mileage_application FOREIGN KEY (application_id) REFERENCES mate_applications (id)
) COMMENT='마일리지 이력';

CREATE TABLE IF NOT EXISTS reports (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    reporter_id    INT NOT NULL,
    reported_id    INT NOT NULL,
    target_type    VARCHAR(10) NOT NULL COMMENT 'MEMBER / REVIEW / COMMENT',
    application_id INT NULL,
    review_id      INT NULL,
    comment_id     INT NULL,
    reason         VARCHAR(30) NOT NULL,
    detail         VARCHAR(1000) NULL,
    status         VARCHAR(10) NOT NULL DEFAULT 'RECEIVED' COMMENT 'RECEIVED / DONE',
    handled_by     INT NULL,
    admin_memo     VARCHAR(500) NULL COMMENT '관리자만 본다 (D55)',
    created_at_utc DATETIME NOT NULL DEFAULT (UTC_TIMESTAMP()),
    handled_at_utc DATETIME NULL,
    INDEX idx_report_status (status, id),
    INDEX idx_report_reported (reported_id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES members (id),
    CONSTRAINT fk_report_reported FOREIGN KEY (reported_id) REFERENCES members (id),
    CONSTRAINT fk_report_application FOREIGN KEY (application_id) REFERENCES mate_applications (id),
    CONSTRAINT fk_report_review FOREIGN KEY (review_id) REFERENCES reviews (id),
    CONSTRAINT fk_report_comment FOREIGN KEY (comment_id) REFERENCES mate_post_comments (id),
    CONSTRAINT fk_report_handler FOREIGN KEY (handled_by) REFERENCES members (id)
) COMMENT='신고';
