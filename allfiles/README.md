<div align="center">

<img src="docs/brand/logo.webp" alt="너랑 갈.지도 로고" width="260" />

# 너랑 갈.지도 · withYouMap

[너랑 갈.지도 노션 템플릿 열기](https://yeeunma.notion.site/Map-Mates-4337fefe963180088fd8e130d392c42c?source=copy_link) · [자료별 안내](./NOTION.md)

**여행 일정으로 만나는 AI 동행 매칭**

**배포 사이트:** [withyoumap.letsgomin.com](https://withyoumap.letsgomin.com)

여행 일정을 짜고, 그 일정에 맞는 동행을 추천받고, 함께 다녀온 뒤 서로를 평가하는 서비스

![Java](https://img.shields.io/badge/Java_21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4-6DB33F?logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI_2-6DB33F?logo=spring&logoColor=white)
![MyBatis](https://img.shields.io/badge/MyBatis-000000)
![MySQL](https://img.shields.io/badge/MySQL_8-4479A1?logo=mysql&logoColor=white)
![Vue](https://img.shields.io/badge/Vue_3-4FC08D?logo=vuedotjs&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-646CFF?logo=vite&logoColor=white)
![Leaflet](https://img.shields.io/badge/Leaflet-199900?logo=leaflet&logoColor=white)
![Docker](https://img.shields.io/badge/Docker_Compose-2496ED?logo=docker&logoColor=white)

<img src="docs/screens/v3/01_home.jpg" alt="홈: 모집 중인 동행 카드와 분류" width="820" />

</div>

## 시연 영상

[![너랑 갈.지도 시연 영상 (YouTube)](https://img.youtube.com/vi/JxXsxX0VywY/maxresdefault.jpg)](https://youtu.be/JxXsxX0VywY)

▶ [YouTube에서 보기](https://youtu.be/JxXsxX0VywY) (약 4분)

## 왜 만들었나

동행을 구하는 글은 많지만, 내 일정과 여행 방식에 맞는 사람을 찾으려면 글을 하나씩 열어 봐야 합니다. 맞는 사람을 찾아도 상대가 믿을 만한지는 알기 어렵습니다.

너랑 갈.지도는 이 과정을 세 단계로 줄입니다.

- **일정에서 출발합니다.** 일정 가운데 함께할 구간을 골라 동행을 모집하고, 그 일정이 매칭의 기준이 됩니다.
- **서로 맞는 사람을 추천합니다.** 내가 상대를 마음에 들어 할지와 상대가 나를 받아 줄지를 함께 계산합니다.
- **다녀온 기록이 신뢰가 됩니다.** 동행을 마치면 서로 평가하고, 그 결과가 여행 여권의 등급으로 쌓입니다.

## 주요 기능

### 일정과 동행 모집

<table>
<tr>
<td width="50%"><img src="docs/screens/v3/11_plan_flow.webp" alt="일정 만들기 흐름: 장소를 이름으로 찾아 지도에서 미리 본 뒤 일정에 담으면 순서대로 경로가 이어진다" /></td>
<td width="50%"><img src="docs/screens/v3/02_mate_detail.jpg" alt="모집글 상세: 여행 경로 지도와 함께할 수 있는 일정, 동행 요청 상태" /></td>
</tr>
<tr>
<td align="center">일정 만들기</td>
<td align="center">모집글 상세</td>
</tr>
</table>

| 기능 | 설명 |
| --- | --- |
| 일정 만들기 | 나라와 지역을 고르고 장소를 담아 일정을 만듭니다. 지도에 경로가 그려집니다. |
| 장소 검색 | 관광지 데이터에서 이름으로 찾습니다. 목록에 없는 곳은 지도에 직접 찍어 넣습니다. |
| 동행 모집 | 일정 가운데 함께할 구간을 골라 모집글을 올립니다. 구간마다 최대 동행 인원(1~10명)을 정합니다. |
| 모집글 보기 | 목록과 지도에서 봅니다. 제목, 본문, 도시, 장소를 키워드로 검색합니다. 지도에서는 작성자 사진 핀과 지역별 모집 수를 확인합니다. 댓글로 물어볼 수 있습니다. |

### 동행 찾기 (매칭)

<table>
<tr>
<td width="50%"><img src="docs/screens/v3/03_match.jpg" alt="동행 찾기 결과: 순위와 함께하는 시간, 예상 비용, 맞는 항목 목록" /></td>
<td width="50%"><img src="docs/screens/v3/12_request_flow.webp" alt="동행 요청과 수락 흐름: 모집글에서 같이 갈 일정을 골라 요청을 보내면, 모집자가 받은 요청에서 수락해 확정 동행이 된다" /></td>
</tr>
<tr>
<td align="center">추천 결과와 근거</td>
<td align="center">동행 요청과 수락</td>
</tr>
</table>

| 기능 | 설명 |
| --- | --- |
| 조건으로 찾기 | 예산, 여행 속도, 관심사, 시작 시간 같은 조건을 넣으면 맞는 모집글을 점수순으로 추천합니다. |
| 말로 찾기 | 원하는 동행을 문장으로 적으면 LLM이 조건 칸을 채웁니다. 원문에 없는 값은 채우지 않습니다. |
| 추천 이유 | 결과마다 어떤 항목이 맞았고 무엇을 미리 이야기해야 하는지 보여 줍니다. |
| 동행 요청 | 모집글에 요청을 보내고, 모집자가 수락하거나 거절합니다. 답이 없는 요청은 자동으로 만료됩니다. |

### AI 챗봇으로 동행 찾기

<img src="docs/screens/v3/10_chat_flow.webp" alt="캐리어 챗봇 흐름: 캐리어를 눌러 대화창을 열고, 문장으로 찾은 뒤 여행지와 날짜를 바꿔 다시 찾고, 모집글 팝업에서 같이 갈 일정을 고른다" width="820" />

화면 아래를 돌아다니는 캐리어 캐릭터를 누르면 대화창이 열립니다. 조건 칸을 채우는 대신 대화로 동행을 찾는 입구입니다.

| 기능 | 설명 |
| --- | --- |
| 대화로 찾기 | "다음 주 토요일 부산에서 바다 보며 걸을 사람"처럼 적으면 맞는 모집글을 잘 맞는 순서로 최대 5개 보여 줍니다. |
| 되묻기 | 여행지나 날짜가 빠지면 무엇이 빠졌는지 되묻고, 다음 답을 앞 문장에 이어서 다시 찾습니다. |
| 조건 바꾸기 | 한 번 찾은 뒤 "부산으로 바꿀래", "31일로 바꾸자"처럼 일부만 말하면 앞 조건에 그 칸만 덮어써 다시 찾습니다. 여행지와 날짜를 다 말하면 새 검색으로 봅니다. |
| 바로 요청 | 모집글을 누르면 팝업에서 지도, 일정, 본문, 댓글을 보고 화면을 떠나지 않은 채 동행을 요청합니다. |
| 대체 안내 | LLM을 쓸 수 없으면 조건으로 찾기 화면으로, 로그인 전이면 로그인으로 안내합니다. |

새 API 없이 말로 찾기와 같은 조건 뽑기(E1)와 매칭(E2)을 차례로 부릅니다. 그래서 챗봇의 결과와 순위는 동행 찾기 화면과 같은 엔진에서 나옵니다. 지도·일정 편집처럼 화면을 꽉 채우는 화면과 로그인·가입 화면에는 나오지 않습니다.

### 동행 이후

<table>
<tr>
<td width="50%"><img src="docs/screens/v3/06_passport.jpg" alt="여행 여권: 등급, 평점, 마일리지, 탐험 기록, 여행 스탬프, 마일리지 내역" /></td>
<td width="50%"><img src="docs/screens/v3/13_stamp_flow.webp" alt="새 스탬프가 생기면 여권이 펼쳐지며 도장이 찍히고, 도장을 누르면 그날의 동행이 열린다" /></td>
</tr>
<tr>
<td align="center">여행 여권</td>
<td align="center">새 도장이 찍히는 연출</td>
</tr>
</table>

| 기능 | 설명 |
| --- | --- |
| 동행 확정·완료 | 수락되면 확정 동행이 됩니다. 일정이 끝나면 완료 처리합니다. |
| 동행 평가 | 완료 후 7일 안에 한 번, 다섯 항목(약속, 매너, 소통, 참여, 다시 함께)으로 평가합니다. 두 사람이 모두 쓰면 바로 공개되고, 한쪽만 쓴 평가는 기한이 지난 뒤 공개됩니다. |
| 여행 여권 | 등급, 평점, 마일리지, 스탬프를 한 화면에 모읍니다. 새 스탬프가 생기면 여권이 펼쳐지며 도장이 찍힙니다. 도장을 누르면 그날의 동행을 다시 봅니다. |
| 여행 지도 | 다녀온 나라와 국내 시도를 지구본(기본)과 지도에 표시하고 탐험률을 보여 줍니다. 색칠된 곳을 누르면 동행 목록이 열립니다. |

### 안전과 운영

| 기능 | 설명 |
| --- | --- |
| 신고·차단 | 회원, 댓글, 받은 평가를 신고합니다. 차단하면 서로의 모집글과 추천에서 빠지고, 주고받던 대기 요청은 만료됩니다. |
| 관리자 | 신고 처리, 평가 숨김, 마일리지 정정, 계정 정지, 배치 실행 이력과 수동 실행. |
| 계정 | 이메일 가입(인증번호 확인), 구글·카카오 로그인, 비밀번호 찾기·재설정, 프로필 사진. |

### 관리자 화면

관리자 계정으로 로그인하면 메뉴에 `관리자`가 생깁니다. 관리자 지정 방법은 [deploy/README.md](deploy/README.md)에 있습니다.

<table>
<tr>
<td width="50%"><img src="docs/screens/v3/14_admin_reports.jpg" alt="관리자 신고 탭: 접수된 신고 목록에서 처리하거나 계정을 정지한다" /></td>
<td width="50%"><img src="docs/screens/v3/15_admin_reviews.jpg" alt="관리자 평가 탭: 평가를 보고 숨기거나 다시 보이게 한다" /></td>
</tr>
<tr>
<td align="center">신고 처리와 계정 정지</td>
<td align="center">평가 관리</td>
</tr>
<tr>
<td width="50%"><img src="docs/screens/v3/16_admin_mileage.jpg" alt="관리자 마일리지 탭: 적립 이력을 조회하고 정정한다" /></td>
<td width="50%"><img src="docs/screens/v3/17_admin_batch.jpg" alt="관리자 배치 탭: 배치 목록과 실행 이력, 수동 실행" /></td>
</tr>
<tr>
<td align="center">마일리지 조회와 정정</td>
<td align="center">배치 이력과 수동 실행</td>
</tr>
</table>

## 화면 흐름

어떤 화면에서 어떤 버튼을 누르면 어느 화면으로 가는지는 [사용자 플로우 문서](docs/11_와이어프레임_사용자플로우.md)에 기능별로 웹·모바일 화면 캡처와 함께 정리했습니다.

## 매칭은 이렇게 계산합니다

<img src="docs/match_flow.png" alt="매칭 계산 흐름: 조건 입력, 후보 검색, 필수 조건 필터(15가지), 양방향 점수(여행 속도 0.30, 예산 0.30, 관심사 0.25, 시작 시간 0.15), 조화평균 순위, 추천 이유. LLM은 문장을 조건 칸으로 옮길 때와 추천 이유를 문장으로 쓸 때만 쓰인다" width="860" />

- **필수 조건을 먼저 거릅니다.** 최대 예산을 넘는지 같은 조건 15가지를 봅니다. 확인할 수 없는 조건은 충족한 것으로 치지 않습니다. 차단한 사이는 후보에서 뺍니다.
- **네 항목을 0~1로 점수화합니다.** 가중치는 여행 속도 0.30, 예산 0.30, 관심사 0.25, 시작 시간 0.15입니다. 비교할 정보가 없는 항목은 0점으로 치지 않고 계산에서 뺍니다. 비교할 수 있는 항목이 두 개 미만이면 점수를 내지 않습니다.
- **양쪽 점수를 조화평균으로 합칩니다.** 동행은 상대가 수락해야 이루어지므로, 한쪽만 높은 후보보다 서로 고르게 맞는 후보가 앞에 옵니다.
- **점수와 순위는 서버만 정합니다.** 매칭 엔진은 DB, HTTP, LLM을 부르지 않는 순수 계산입니다. 비교용으로 필터만(E0), 코사인 유사도(E1), 한 방향(E2), 양방향(E3) 네 전략을 같은 모양으로 두었고, 서비스는 E3을 씁니다.

**LLM이 하는 일은 두 가지뿐입니다.**

| 일 | 검증 |
| --- | --- |
| 문장으로 적은 조건을 조건 칸으로 옮기기 | 원문에 없는 값과 목록 밖 코드는 지웁니다. 해석하지 못한 칸은 따로 표시합니다. |
| 추천 이유를 문장으로 쓰기 | 근거에 없는 숫자, 금지어, 빠진 "미리 이야기할 점"이 있으면 버리고 템플릿 문장으로 바꿉니다. |

## 등급과 평가

- 평가 한 건은 다섯 항목(1~5점)에 가중치 30·30·20·10·10을 곱해 20~100점으로 만듭니다.
- 평가가 적을 때 한두 건에 휘둘리지 않도록, 70점짜리 평가 5건을 미리 받은 것으로 치고 평균을 냅니다(보정 점수).
- 등급은 평가 건수와 보정 점수를 함께 봅니다. 건수가 모자라면 점수가 높아도 올라가지 않습니다.

| 등급 | 조건 |
| --- | --- |
| NAVIGATOR | 평가 10건 이상, 보정 점수 85 이상 |
| PATHFINDER | 평가 5건 이상, 보정 점수 70 이상 |
| EXPLORER | 평가 3건 이상, 보정 점수 60 이상 |
| BEGINNER | 그 밖 |

## 동행 요청의 상태

<img src="docs/app_states.png" alt="동행 요청 상태: 대기에서 모집자가 수락하면 확정, 양쪽이 모두 완료하면 완료가 되어 평가·여권 도장·마일리지로 이어진다. 대기에서는 거절·취소·만료로, 확정에서는 취소·미완료로 끝날 수 있다" width="860" />

요청 하나는 대기 → 확정 → 완료의 길을 갑니다. 만료와 미완료는 사람이 누르지 않아도 아래의 자동 작업이 처리합니다.

## 자동으로 도는 작업

정해진 시각에 서버가 돌리고, 관리자 화면(`/admin/batch`)에서 이력을 보거나 바로 실행할 수 있습니다. 모두 여러 번 돌아도 결과가 같습니다.

| 작업 | 하는 일 | 주기 |
| --- | --- | --- |
| 대기 요청 만료 | 답이 없는 동행 요청을 만료 처리합니다. | 10분마다 |
| 모집 자동 마감 | 마감할 때가 된 모집글을 닫습니다. | 10분마다 |
| 완료 만료 | 기한 안에 완료 처리되지 않은 확정 동행을 만료 처리합니다. | 매시 10분 |
| 평가 공개 | 공개할 때가 된 평가를 공개합니다. | 매시 20분 |

## 구조

<img src="docs/architecture.png" alt="시스템 구조: 브라우저의 Vue 화면이 HTTPS로 Caddy에 닿고, Caddy가 /api 요청을 Spring Boot로 넘기며, Spring Boot가 MySQL과 외부 서비스(SSAFY GMS, 구글·카카오 로그인, SMTP)를 쓴다. 브라우저는 OpenStreetMap에서 지도를 받는다. 서버 한 대에서 Docker Compose로 돈다. main에 병합하면 GitHub Actions가 SSH로 서버에 접속해 배포한다" width="860" />

서비스는 AWS EC2(서울 리전) 1대에서 Docker Compose로 돌아갑니다. 사용자의 요청은 파란 선을 따라 Caddy → Spring Boot → MySQL로 갑니다. Caddy는 HTTPS 인증서와 빌드된 화면 파일을 맡고 `/api`만 서버로 넘깁니다. 지도 타일과 해외 장소 검색은 브라우저가 직접 부릅니다. `main`에 병합하면 GitHub Actions가 서버에 접속해 컨테이너를 다시 올립니다.

| 구분 | 기술 |
| --- | --- |
| Frontend | Vue 3, Vite, Pinia, Vue Router, Bootstrap 5, Leaflet(지도), d3-geo(여행 지도·지구본) |
| Backend | Java 21, Spring Boot 4.1, MyBatis, Spring AI 2 |
| Database | MySQL 8 (22개 테이블, `back/sql/migration`의 번호 붙은 SQL로 관리) |
| 인증 | JWT, 구글·카카오 로그인, 이메일 인증번호(SMTP) |
| LLM | SSAFY GMS (OpenAI 호환) |
| 배포 | Docker Compose (Caddy + Spring Boot + MySQL), GitHub Actions 자동 배포 |
| 협업 | GitHub(PR 리뷰), GitLab(제출), Notion(설계 문서·작업 보드) |

| 경로 | 내용 |
| --- | --- |
| [`back/`](https://lab.ssafy.com/s16/a11/project/finalproject/mapmates_3-kkm-mye/back) | Spring Boot REST API 서버. [back/README.md](https://lab.ssafy.com/s16/a11/project/finalproject/mapmates_3-kkm-mye/back/-/blob/master/README.md) |
| [`front/`](https://lab.ssafy.com/s16/a11/project/finalproject/mapmates_3-kkm-mye/front) | Vue 화면. [front/README.md](https://lab.ssafy.com/s16/a11/project/finalproject/mapmates_3-kkm-mye/front/-/blob/master/README.md) |
| [`allfiles/deploy/`](deploy) | 서버 배포 파일과 절차. [deploy/README.md](deploy/README.md) |
| [`allfiles/docs/`](docs) | [사용자 플로우](docs/11_와이어프레임_사용자플로우.md). 화면 캡처는 [`screens/v3`](docs/screens/v3). 01~10번 문서와 `screens`의 나머지 그림, `wireframes`는 이전 버전의 산출물입니다. |

기능 정의서, ERD, API 명세서, 와이어프레임은 팀 Notion에서 관리합니다.

## 실행 방법

사전 준비: JDK 21, Node 20 이상, MySQL 8

```bash
# 1) DB 만들기. 마이그레이션을 번호 순서대로 실행한다
mysql -u<계정> -p -e "CREATE DATABASE mapmates3 DEFAULT CHARACTER SET utf8mb4"
mysql -u<계정> -p mapmates3 < back/sql/migration/V001__init_schema.sql
mysql -u<계정> -p mapmates3 < back/sql/migration/V002__mate_post_close_reason.sql
mysql -u<계정> -p mapmates3 < back/sql/migration/V003__plan_item_max_mates.sql

# 2) 백엔드 (http://localhost:8080)
cd back
cp src/main/resources/application-private.properties.example src/main/resources/application-private.properties   # 값 입력 (git 제외)
./mvnw spring-boot:run

# 3) 프론트엔드 (http://localhost:5173)
cd front
npm install
npm run dev
```

**설정 값**은 `back/src/main/resources/application-private.properties`에 넣습니다. 이 파일은 저장소에 올라가지 않습니다.

| 값 | 쓰는 곳 | 비어 있으면 |
| --- | --- | --- |
| `spring.mail.*`, `mapmates.mail.from` | 가입 인증번호, 비밀번호 재설정 메일 | 메일을 보내지 않고 서버 로그에 내용을 남깁니다. 실제 사용자는 인증번호를 받을 수 없습니다 |
| `mapmates.oauth.{google,kakao}.*` | 구글·카카오 로그인 | 소셜 로그인만 꺼집니다 |
| `spring.ai.openai.api-key` | 말로 찾기, 챗봇, 추천 이유 문장 | 이 기능들만 꺼집니다. 챗봇은 조건으로 찾기로 안내합니다 |
| `mapmates.jwt.secret` | 로그인 토큰 서명 | 개발용 기본값을 씁니다. 배포할 때는 반드시 바꿉니다 |

- 로컬에서 이메일 인증 없이 가입해 보려면 `mapmates.email-verification.required=false`로 둡니다.
- 관광지 데이터는 SSAFY 제공 `ssafy_trip` DB에서 가져옵니다. 넣는 방법은 [deploy/README.md](deploy/README.md)의 "관광지 데이터"에 있습니다. 없으면 장소 검색이 비어 있습니다.
- 테스트는 `mapmates3_test` DB에 같은 마이그레이션을 실행한 뒤 `back`에서 `./mvnw test`로 돌립니다.

**서버 배포**는 Docker Compose로 합니다. `main`에 병합하면 GitHub Actions가 서버에서 새 코드를 받아 컨테이너를 다시 띄웁니다(문서만 바뀐 병합은 건너뜁니다). 새 마이그레이션은 자동으로 실행하지 않습니다. 절차는 [deploy/README.md](deploy/README.md)에 있습니다.

## 검증한 것과 남은 일

**확인한 것**

- API 테스트와 단위 테스트(테스트 클래스 28개)를 로컬 MySQL로 돌립니다.
- PR을 리뷰할 때 Docker로 띄워 브라우저에서 화면을 확인했습니다. PC 폭과 모바일 폭(390px)을 함께 봤습니다.
- 가입 → 일정 → 모집 → 추천 → 요청 → 수락 → 완료 → 평가 → 여권 흐름을 실제 관광지 데이터로 끝까지 돌렸습니다.

**남은 일**

- 화면 자동화 테스트는 없습니다.
- 챗봇은 마지막으로 찾은 조건만 기억합니다. 조건을 덮어쓸 수는 있지만 "그 조건은 빼 줘"처럼 없애는 말은 알아듣지 못하고, 새로고침하면 잊습니다.
- 해외 일정의 도시 정보가 나라 이름으로 들어가는 문제가 있습니다.
- 새 마이그레이션은 서버에서 손으로 실행해야 합니다.
- 관리자 신고 화면에서는 평가 신고의 "사실과 다른 내용·기타" 사유가 "기타"로만 보입니다.

## 만든 사람

<table>
  <tr>
    <td align="center">
      <a href="https://github.com/77romin">
        <img src="https://github.com/77romin.png" width="120" alt="77romin 프로필 사진" /><br />
        <b>김강민 (77romin)</b>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/yeeunma">
        <img src="https://github.com/yeeunma.png" width="120" alt="yeeunma 프로필 사진" /><br />
        <b>마예은 (yeeunma)</b>
      </a>
    </td>
  </tr>
</table>

### 역할 분담

| 영역 | 김강민 ([77romin](https://github.com/77romin)) | 마예은 ([yeeunma](https://github.com/yeeunma)) |
|---|---|---|
| 핵심 주제 | **매칭 엔진과 신뢰(평가·여권)** | **일정·모집과 LLM** |
| 회원 | 가입·로그인, 이메일 인증, 소셜 로그인, 프로필 | 로그인·회원가입·비밀번호 찾기 화면 디자인 |
| 일정·모집 | - | 일정과 지도, 모집글, 동행 요청 보내기 |
| 매칭 | 매칭 엔진(필터, 양방향 점수, 순위, 근거), 동행 찾기 화면, 캐리어 챗봇 | 말로 찾기, 추천 이유 문장(LLM) |
| 동행 | 받은 요청 수락·거절, 확정·완료, 평가, 여행 여권, 여행 지도 | 홈, 동행 모집 화면 |
| 안전·운영 | 신고·차단, 관리자 화면(신고·평가·마일리지), 서버 배포 | 화면 디자인 정리 |
| 공통 | 공유 파일(의존성, 에러 코드, 마이그레이션) 관리, 코드 리뷰 | Notion API 명세서 관리, 코드 리뷰 |

## 감사 인사

- **SSAFY(삼성 청년 SW·AI 아카데미)**: 프로젝트 명세, 관광지 데이터, GMS(LLM 게이트웨이)
- **[OpenStreetMap](https://www.openstreetmap.org/) · [Leaflet](https://leafletjs.com/)**: 지도
- **[Spring AI](https://docs.spring.io/spring-ai/reference/) · [Bootstrap](https://getbootstrap.com/) · [Pretendard](https://github.com/orioncactus/pretendard)**

<br />

---

이 저장소의 이전 프로젝트(2026-11-08까지의 작업)는 커밋 이력과 `db-project` 브랜치에 남아 있습니다.
