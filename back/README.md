# 너랑 갈.지도 (MapMates) Backend

AI 여행 동행 매칭 서비스의 REST API 서버. Java 21, Spring Boot 4, MyBatis, MySQL 8.

설계 문서(기능 정의서, ERD, API 명세서)는 팀 Notion 에 있다. 이 저장소는 API 명세서 v0.4.3, ERD v5.1 을 따른다.

## 로컬 실행

1. DB 를 만들고 마이그레이션을 번호 순서대로 실행한다.

   ```
   mysql -u ssafy -p -e "CREATE DATABASE mapmates3 DEFAULT CHARACTER SET utf8mb4"
   mysql -u ssafy -p mapmates3 < sql/migration/V001__init_schema.sql
   mysql -u ssafy -p mapmates3 < sql/migration/V002__mate_post_close_reason.sql
   mysql -u ssafy -p mapmates3 < sql/migration/V003__plan_item_max_mates.sql
   ```

2. 서버를 띄운다. (http://localhost:8080)

   ```
   ./mvnw spring-boot:run
   ```

배포 값과 개인 키는 `src/main/resources/application-private.properties` 에 둔다. 이 파일은 git 에 올리지 않는다. 항목은 같은 폴더의 `.example` 파일을 본다.

소셜 로그인은 `mapmates.oauth.{google,kakao}.client-id` 가 비어 있으면 꺼진다. 켜려면 구글·카카오 콘솔에 콜백 주소 `{mapmates.oauth.redirect-base}/api/auth/oauth2/{google|kakao}/callback` 을 등록하고 키를 private 파일에 넣는다.
프로필 사진은 `mapmates.upload-dir` 아래 `profile` 폴더에 저장한다. 배포 서버에서는 지워지지 않는 경로로 바꾼다.

## 테스트

API 테스트는 로컬 MySQL 의 `mapmates3_test` 를 쓴다. 같은 마이그레이션을 이 DB 에도 실행해 둔다.

```
./mvnw test
```

## DB 변경

`sql/migration/V002__설명.sql` 처럼 새 번호 파일을 추가한다. 병합된 파일은 고치지 않는다. 번호는 먼저 팀에 알리고 쓴다.

## 패키지

```
com.ssafy.mapmates
├── controller  요청 형식 검증, 서비스 호출
├── service     비즈니스 규칙, 권한 검증, 상태 전이, 트랜잭션
├── dao         MyBatis Mapper (SQL 은 resources/mapper)
├── dto         요청(XxxRequest), 응답(XxxResponse), 테이블 매핑(Xxx)
├── config      Web 설정 (CORS, 인터셉터)
└── common      에러 코드, 공통 예외 처리, JWT, 로그인 회원 주입, 목록 응답
```

- 에러는 `{ "code": "EMAIL_DUPLICATED", "message": "..." }` 와 HTTP 상태로 답한다. 새 에러는 `common/ErrorCode` 에 추가한다.
- 로그인이 필요한 API 는 컨트롤러 파라미터에 `@LoginMember LoginUser user` 를 받는다. 관리자 API 는 `@LoginMember(admin = true)`.
- 목록은 `PageResponse` (items, page, size, total) 로 답한다. size 는 기본 20, 상한 50.

## 구현된 API

아래 표는 회원, 평가·여권, 차단, 관리자 API 만 적은 것이다. 일정(B), 모집글(C), 동행 요청(D), 매칭(E), 신고(G1, G2, H1, H2), 배치(H3~H5), 비밀번호(A13~A15)까지 전체 목록은 Notion API 명세서에 있고, 코드는 `controller` 패키지에 영역별로 나뉘어 있다.

| ID | 메서드 | 경로 | 하는 일 |
|---|---|---|---|
| A1 | POST | /api/auth/join | 이메일 가입 (인증한 이메일만, 아니면 `EMAIL_NOT_VERIFIED`) |
| A2 | POST | /api/auth/login | 이메일 로그인 |
| A3 | POST | /api/auth/logout | 로그아웃 |
| A4 | GET | /api/members/me | 내 정보 |
| A5 | PUT | /api/members/me | 닉네임·자기소개 수정 |
| A6 | DELETE | /api/members/me | 탈퇴 |
| A7 | PUT | /api/members/me/profile | 나의 여행 성향 저장 |
| A8 | GET | /api/members/{memberId}/profile | 여행자 공개 프로필 |
| A9 | GET | /api/auth/oauth2/{provider} | 구글·카카오 로그인 화면으로 보내기 (302) |
| A9-1 | GET | /api/auth/oauth2/{provider}/callback | 로그인 처리 후 프론트 `/oauth/callback#token=...` 으로 보내기 (302) |
| A10 | PUT | /api/members/me/profile-image | 프로필 사진 올리기 (multipart `image`, JPG·PNG, 5MB) |
| A11 | DELETE | /api/members/me/profile-image | 프로필 사진 지우기 |
| A12 | GET | /api/members/nickname/check | 닉네임 중복 확인 |
| A16 | POST | /api/auth/email/check | 이메일 중복 확인 |
| A17 | POST | /api/members/me/signup | 소셜 가입 마무리 (닉네임, 약관) |
| A18 | POST | /api/auth/email/code | 가입할 이메일로 인증번호 보내기 (6자리, 5분 유효, 60초에 한 번) |
| A19 | POST | /api/auth/email/verify | 인증번호 확인 (5번 틀리면 다시 받아야 함, 인증은 30분 유효) |
| F1 | POST | /api/mates/companions/{applicationId}/reviews | 동행 평가 (완료하고 7일 안, 한 번만) |
| F2 | GET | /api/members/me/passport | 여행 여권 (등급·평점·마일리지·스탬프) |
| F3 | GET | /api/members/me/mileage | 내 마일리지 이력 |
| F4 | GET | /api/members/me/atlas | 다녀온 나라·시도와 탐험률 |
| G3 | DELETE | /api/members/{memberId}/block | 차단 해제 |
| G4 | GET | /api/members/me/blocks | 차단 목록 |
| H6 | GET | /api/admin/reviews | 평가 목록 (`flagged=true` 면 신고된 평가만) |
| H7 | PATCH | /api/admin/reviews/{reviewId} | 평가 숨김·다시 보이기 |
| H8 | POST | /api/admin/mileage/corrections | 마일리지 정정 |
| H9 | GET | /api/admin/mileage | 마일리지 이력 (`memberId` 로 거르기) |
| H10 | PATCH | /api/admin/members/{memberId}/status | 계정 정지·해제 |
