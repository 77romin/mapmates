import http from './http'

/** 일정(B1~B6)과 장소 검색(B7). 이름 옆 주석은 API 명세서의 ID 다. */

export const planApi = {
  list: (params) => http.get('/plans', { params }), // B1
  get: (planId) => http.get(`/plans/${planId}`), // B2
  create: (body) => http.post('/plans', body), // B3
  update: (planId, body) => http.put(`/plans/${planId}`, body), // B4
  remove: (planId) => http.delete(`/plans/${planId}`), // B5
  // 지도는 3초가 기준이다 (개발 컨벤션 8.4)
  route: (points) => http.post('/plans/route', { points }, { timeout: 3000 }), // B6
}

export const attractionApi = {
  search: (params) => http.get('/attractions', { params }), // B7
}
