# 너랑 갈.지도 (mapmates) — Backend

> 너랑 갈 다음 여행을 지도 위에 · Find your route. Meet your mates.

Spring Boot 4.1 + MyBatis + MySQL + Spring AI 2.0 + Spring Batch 기반 REST API 서버다.
설계 문서(요구사항, ERD, API 설계서, 클래스 다이어그램)는 `allfiles` 저장소의 `docs/`에 있다.

## 기술 스택

| 구분 | 사용 |
|---|---|
| 언어·프레임워크 | Java 21, Spring Boot 4.1.2 (Spring MVC) |
| DB | MySQL 8, MyBatis (어노테이션 Mapper) |
| AI | Spring AI 2.0.2 (OpenAI 호환, SSAFY GMS) |
| 배치 | Spring Batch (`spring-boot-starter-batch-jdbc`, 메타데이터는 MySQL), `@Scheduled` |
| 인증 | JWT(HS256), 비밀번호 PBKDF2 해시 |
| 외부 데이터 | 한국관광공사 관광지, 기상청 단기예보, 한국환경공단 전기차 충전소, KOPIS 공연, 서울시 문화행사, 뉴스 RSS, OpenTripMap(해외 관광지), 한국어 위키백과·위키미디어 공용(해외 소개 글·사진), Open-Meteo(해외 날씨) |

## 패키지 구조

```
com.ssafy.mapmates
├── controller   REST API (Member, Attraction, Plan, Mate, Hotplace, Board, News, Ai, Admin)
├── service      비즈니스 로직, 외부 API 연동
├── dao          MyBatis Mapper
├── dto          데이터 객체
├── tool         Spring AI Tool 6종 (관광지 검색, 날씨, 경로, 내 플랜, 문서 검색, 공연 검색)
├── planner      다중 Tool 호출 계획·검증·실행 (TripPlanner)
├── algorithm    동선 최적화, 추천, 거리·일출일몰 계산
├── batch        Spring Batch 작업 4종, 스케줄러, 수동 실행·이력 조회(BatchAdminService)
├── overseas     해외 여행지: OpenTripMap·위키 연동(OverseasPlaceService), 국가·도시 테이블 자동 준비
├── config       Web, Spring AI, 초기 데이터
└── common       JWT, 인증 인터셉터, 예외 처리
```

## 실행 방법

```bash
# 1) DB 생성과 데이터 적재 (SSAFY 제공 ssafy_trip DB가 있어야 한다)
mysql -ussafy -p --default-character-set=utf8mb4 < src/main/resources/sql/schema.sql
mysql -ussafy -p --default-character-set=utf8mb4 < src/main/resources/sql/data.sql

# (선택) 시연용 더미 데이터: 커뮤니티 글·댓글, 메이트 모집글. 서버를 한 번 실행해 기본 계정이 생긴 뒤에 넣는다
mysql -ussafy -p --default-character-set=utf8mb4 < src/main/resources/sql/dummy_community.sql
mysql -ussafy -p --default-character-set=utf8mb4 < src/main/resources/sql/dummy_mates.sql

# 2) 키 설정
cp src/main/resources/application-private.properties.example src/main/resources/application-private.properties
#   spring.ai.openai.api-key = SSAFY GMS 키
#   datago.service-key       = 공공데이터포털 인증키
#   kopis.service-key        = KOPIS 공연예술통합전산망 서비스 키
#   seoul.api-key            = 서울 열린데이터 광장 인증키
#   opentripmap.api-key      = OpenTripMap 키 (해외 관광지, https://dev.opentripmap.org 무료 발급)
#   DB 계정이 ssafy/ssafy 가 아니면 spring.datasource.username / password 도 여기에 적는다

# 3) 실행 (http://localhost:8080)
./mvnw spring-boot:run
```

`application-private.properties`는 `.gitignore`에 있어 저장소에 올라가지 않는다. `application.properties`가 `spring.config.import=optional:classpath:application-private.properties`로 읽으므로 이 파일의 값이 우선한다. 키가 비어 있는 기능은 건너뛴다.

최초 기동 시 시연용 계정(`admin`, `mate1`, `mate2`)과 공지 1건이 생성된다. (`config/DataInitializer`) `admin`은 관리자 권한(`role = 'ADMIN'`)이다.
다른 계정을 관리자로 쓰려면 아래처럼 바꾼 뒤 다시 로그인한다. 권한은 로그인 때 발급한 JWT에 담기므로 기존 토큰에는 반영되지 않는다.

```sql
UPDATE members SET role = 'ADMIN' WHERE user_id = '<아이디>';
```

서버가 시작할 때 아래를 자동으로 준비하므로 예전 `schema.sql`로 만든 DB에서도 SQL을 따로 돌리지 않아도 된다.

- `BatchSchemaInitializer`: Spring Batch 메타데이터 테이블(`BATCH_*`)과 `attraction_enrich_log`(보강 배치가 확인한 장소 기록)
- `OverseasSchemaInitializer`: `countries`·`cities` 테이블과 기본 11개국 15개 도시, 비어 있으면 `contenttypes` 8종(해외 관광지가 외래키로 참조), `attractions`의 `country_code`·`city_id`·`source`·`external_id`·`title_en`·`image_credit` 컬럼과 인덱스. 이미 저장된 해외 사진 주소 중 위키미디어가 거절하는 썸네일 크기(예: 400px)를 [허용된 크기](https://w.wiki/GHai)로 고친다
문서 검색 Tool은 AI 서버(`allfiles/ai-server`, 8000번 포트)를 호출한다. AI 서버가 꺼져 있으면 빈 결과로 처리한다.

## 기능

### 기본 기능
- **관광지**: 시도·구군·유형(8종) 필터, 이름·주소 검색, 상세 조회
- **회원**: 가입, 수정, 조회, 탈퇴, 로그인, 로그아웃, 비밀번호 찾기(임시 비밀번호)

### 추가 기능
- **여행 계획**: 일자별 방문지·경비·메모·예산 저장, 순서 변경, 이동 수단별 경로(자동차·도보 실제 도로, 대중교통 길찾기 링크)
- **핫플레이스**: 사진·좌표·방문일·유형·설명 등록
- **메이트**: 모집글, 참여 신청, 수락·거절, 공동 편집, 취향 일치도, 중간 집결지
- **부가정보**: 날씨, 일출·일몰, 전기차 충전소, 주변 축제·상권
- **공연·행사**: KOPIS 공연 목록·상세·시설, 서울시 문화행사, 공연장 주변 장소 추천

### 심화 기능
- **공지사항·게시판**: CRUD, 검색, 댓글 (공지는 관리자만 작성)
- **여행 뉴스**: 키워드별 RSS 수집 후 DB 저장·조회 (배치가 미리 수집)
- **해외 여행지**: 국가·도시별 관광지 조회, 해외 날씨(Open-Meteo), 현지 시간대 일출·일몰
- **배치**: 아래 [배치](#배치) 참고
- **알고리즘**: 동선 최적화(Held-Karp / 최근접 이웃 + 2-opt), 코사인 유사도 추천, 기하 중앙값
- **AI 길잡이**: 단일·다중 Tool 호출, Planner

## Spring AI 구조

| 역할 | 구현 |
|---|---|
| Client | `AiController`, `AiService` |
| Tool | `tool` 패키지 — 로직은 Service에 위임 |
| Resource | `planner/StepResult` (Tool 실행 결과) |
| Prompt | `resources/prompts/system.txt`, `planner.txt` |
| Planner | `planner/TripPlanner` — 계획(LLM) → 검증(서버) → 실행(서버) |

`POST /api/ai/chat` 의 `mode`로 호출 방식을 고른다.

| mode | 동작 |
|---|---|
| `simple` | LLM만 호출 |
| `single` | `tool`로 지정한 Tool 하나만 제공 (단일 Tool 검증) |
| `multi` | 모든 Tool 제공, LLM이 연쇄 호출 |
| `planner` | Planner가 순서를 정하고 서버가 실행, 결과를 Prompt에 통합 (기본) |

```bash
curl -X POST http://localhost:8080/api/ai/chat -H "Content-Type: application/json" \
  -d '{"message":"Busan 2-day course with weather","mode":"planner"}'
```

장소 추천 단계는 "AI가 조건에 맞는 장소를 추천 → 서버가 DB에 등록된 장소인지 확인 → 부족하면 주변 실제 장소에서 보충" 순서로 동작한다. 그래서 질문의 조건(동행, 일수, 분위기)에 따라 결과가 달라지고, 답에 쓰이는 장소는 모두 DB에 있는 장소다.

Planner 실행 예 — "이번 주말 부산 1박2일 코스 짜줘. 날씨도 알려줘"

```
SEARCH_ATTRACTIONS (region=부산, AI 추천 → DB 확인)
   └ 결과의 첫 장소 좌표 → GET_WEATHER (lat=35.0230, lng=128.8169)
   └ 결과의 번호 목록   → OPTIMIZE_ROUTE (attractionNos=[58599, 58600, ...])
→ 세 결과를 Prompt에 넣어 최종 응답 생성
```

고찰(단일/다중 Tool 비교, 장단점, AI Server 분리 설계)은 `allfiles/docs/09_AI_고찰보고서.md`에 있다.

## 배치

`batch` 패키지. 작업마다 `JobConfig`가 있고, `BatchScheduler`가 cron으로, 관리자 API가 수동으로 `BatchRunner`를 통해 실행한다. 실행 파라미터 `trigger`(SCHEDULE / MANUAL)로 실행 방식을 구분한다. 같은 작업이 이미 실행 중이면 수동 실행은 409로 거절한다.

| 작업 | 구성 | 기본 cron (Asia/Seoul) |
| --- | --- | --- |
| `newsCollectJob` | Tasklet 2단계: 키워드별 RSS 수집 → 보관 기간(30일) 지난 뉴스 삭제 | `0 0 * * * *` 매시 정각 |
| `attractionEnrichJob` | 청크(20): 사진·소개 글이 빈 관광지 읽기 → 국내는 관광공사 API, 해외는 OpenTripMap 상세 + 한국어 위키백과(이름·소개 글·사진), 문서 사진이 없으면 위키미디어 공용 60m 안 사진 → 저장하고 확인 기록 남김 | `0 30 3 * * *` 매일 03:30 |
| `overseasImportJob` | 청크(도시 1개): `cities`의 도시마다 OpenTripMap에서 종류별 관광지 수집 → `(source, external_id)` 기준 upsert | `0 0 4 * * MON` 매주 월 04:00 |
| `mateAutoCloseJob` | Tasklet: 여행 시작일이 지난 OPEN 모집글을 CLOSED로 | `0 5 0 * * *` 매일 00:05 |

설정 (`application.properties`)

| 키 | 기본값 | 뜻 |
| --- | --- | --- |
| `mapmates.batch.schedule-enabled` | `true` | `false`면 자동 실행만 끈다 (수동 실행은 된다) |
| `mapmates.batch.*.cron` | 위 표 | 작업별 실행 시각 |
| `mapmates.batch.news.keywords` | 국내 여행, 지역 축제 … | 미리 모을 뉴스 키워드 |
| `mapmates.batch.news.retention-days` | `30` | 뉴스 보관 일수 |
| `mapmates.batch.enrich.limit` / `overseas-limit` | `300` / `1000` | 한 번에 보강할 국내 / 해외 장소 수 (공공데이터 일일 한도 고려) |
| `mapmates.batch.enrich.recheck-days` | `30` | 찾지 못한 장소를 다시 확인하기까지의 일수 |
| `mapmates.batch.overseas.kinds` | `interesting_places:2:150;foods:1:40` | OpenTripMap 종류:최소 평점:개수, 세미콜론으로 구분 |

키가 없으면 해당 대상은 건너뛴다. 예를 들어 `opentripmap.api-key`가 비어 있으면 `overseasImportJob`은 읽을 도시가 없어 바로 끝난다.
해외 데이터는 수집 → 보강 순서로 돌려야 한국어 이름·소개 글·사진이 채워진다.

## 주요 API

전체 목록은 `allfiles/docs/05_API설계서.md` 참고.

| 영역 | 예 |
|---|---|
| 인증 | `POST /api/auth/join`, `/login`, `/find-password` |
| 관광지 | `GET /api/attractions?sidoCode=6&contentTypeId=12`, `/{no}`, `/{no}/weather`, `/{no}/chargers`, `/{no}/nearby?kind=festival` |
| 플랜 | `GET·POST /api/plans`, `PUT·DELETE /api/plans/{id}`, `POST /api/plans/optimize`, `GET /api/plans/{id}/meeting-point` |
| 메이트 | `GET·POST /api/mates`, `POST /api/mates/{id}/apply`, `POST /api/mates/applications/{id}/accept` |
| 커뮤니티 | `GET·POST /api/boards`, `POST /api/boards/{id}/comments`, `GET /api/news` |
| 해외 | `GET /api/attractions/countries`, `/cities?countryCode=JP`, `GET /api/attractions?countryCode=JP&cityId=3` (`countryCode` 기본값 KR) |
| AI | `POST /api/ai/chat` |
| 관리자 (ADMIN) | `GET /api/admin/batch/jobs`, `GET /api/admin/batch/executions?jobName=&size=20`, `POST /api/admin/batch/jobs/{jobName}/run` (202) |
