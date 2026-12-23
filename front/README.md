# 너랑 갈.지도 (MapMates) Frontend

AI 여행 동행 매칭 서비스의 화면. Vue 3, Vite, Pinia, Vue Router, Bootstrap 5, Leaflet(지도), d3-geo(여행 지도).

## 실행

```
npm install
npm run dev        # http://localhost:5173
```

백엔드(`back` 저장소)가 `http://localhost:8080` 에 떠 있어야 한다. 주소를 바꾸려면 `.env.example` 을 `.env.local` 로 복사해 `VITE_API_BASE` 를 고친다.

## 구조

- `src/api` 서버 호출. `http.js` 는 토큰 첨부와 에러 변환, `index.js` 는 API 명세서 ID 별 함수
- `src/stores` 로그인 상태(`auth`), 알림(`toast`)
- `src/views` 화면, `src/components` 공용 컴포넌트
- `src/utils/codes.js` 서버 코드 값과 화면 문구, `format.js` 현지 시각 표시
- 색·간격·모서리는 `src/style.css` 의 `--mm-*` 변수만 쓴다. 기준은 `DESIGN.md`

## 화면

| 경로 | 화면 | API |
|---|---|---|
| `/` | 홈. 화면 아래의 캐리어 챗봇(`components/chat`)은 홈과 대부분의 화면에 함께 나온다 | E1, E2, E4 |
| `/plans`, `/plans/new`, `/plans/:planId` | 내 일정 목록, 일정 만들기·고치기 | B |
| `/mates`, `/mates/map` | 동행 모집 목록, 지도로 보기 | C |
| `/mates/:postId` | 모집글 상세, 댓글, 동행 요청 | C, D1 |
| `/mates/new`, `/mates/:postId/edit` | 모집글 쓰기·고치기 | C |
| `/login`, `/join` | 로그인, 회원가입 | A1, A2, A12, A16, A18, A19 |
| `/oauth/callback`, `/signup/complete` | 소셜 로그인 처리, 가입 마무리 | A9, A17 |
| `/password/find`, `/password/reset` | 비밀번호 찾기, 재설정 (S15) | A14, A15 |
| `/mypage` | 내 정보, 여행 성향, 탈퇴 | A4~A7 |
| `/members/:memberId` | 여행자 공개 프로필, 신고, 차단 (S12) | A8, G1, G2 |
| `/match` | 동행 찾기: 조건 입력과 추천 결과 (S02, S03) | E1~E4 |
| `/companions` | 받은 요청, 확정 동행 (S07) | D4~D8, G1, G2 |
| `/passport` | 여행 여권, 받은 평가, 마일리지 이력 | F2, F3 |
| `/passport/map` | 여행 지도 (다녀온 나라·시도) | F4 |
| `/admin/reports` | 관리자 신고 관리 (S13) | H1, H2 |
| `/admin/reviews` | 관리자 평가 관리 | H6, H7 |
| `/admin/mileage` | 관리자 마일리지 정정·이력 | H8, H9 |
| `/admin/batch` | 관리자 배치 이력·수동 실행 (S24) | H3~H5 |
