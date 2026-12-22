# 너랑 갈.지도 (MapMates) Frontend

AI 여행 동행 매칭 서비스의 화면. Vue 3, Vite, Pinia, Vue Router, Bootstrap 5.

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
| `/login`, `/join` | 로그인, 회원가입 | A1, A2, A12, A16, A18, A19 |
| `/mypage` | 내 정보, 여행 성향, 탈퇴 | A4~A7 |
| `/members/:memberId` | 여행자 공개 프로필, 신고, 차단 (S12) | A8, G1, G2 |
| `/match` | 동행 찾기: 조건 입력과 추천 결과 (S02, S03) | E2 |
| `/companions` | 받은 요청, 확정 동행 (S07) | D4~D8, G1, G2 |
| `/admin/reports` | 관리자 신고 관리 (S13) | H1, H2 |
