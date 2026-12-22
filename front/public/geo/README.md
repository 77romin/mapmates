# 여행 지도 경계 (S11)

- `world.json`: Natural Earth 1:110m 나라 경계 (public domain). `code` = ISO 3166-1 alpha-2 (`ISO_A2_EH`), `name` = 한국어 이름. 남극 제외, 좌표 소수 둘째 자리.
  - 1:110m 이라 싱가포르처럼 아주 작은 나라는 경계가 없다. 그런 나라는 지도 아래 목록에만 나온다.
- `kr-sido.json`: southkorea/southkorea-maps `kostat/2013/json/skorea_provinces_geo_simple.json` (통계청 2013 시도 경계). `code` 는 서비스가 쓰는 관광공사 지역 코드(1 서울 … 39 제주)로, `name` 은 `utils/trip.js` 의 SIDOS 짧은 이름(서울, 강원 …)으로 바꿨다.
  - 이용 조건: 저장소 README 의 License 절에 KOSTAT 자료는 "Free to share or remix" 로 적혀 있다.
