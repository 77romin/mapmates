import http from './http'

/** 동행 모집글(C1~C6, C13), 댓글(C10~C12), 동행 요청(D1~D3), 추천 결과 클릭 기록(E4). 이름 옆 주석은 API 명세서의 ID 다. */

export const mateApi = {
  search: (params) => http.get('/mates', { params }), // C1
  get: (postId) => http.get(`/mates/${postId}`), // C2
  create: (body) => http.post('/mates', body), // C3
  update: (postId, body) => http.put(`/mates/${postId}`, body), // C4
  close: (postId) => http.post(`/mates/${postId}/close`), // C5
  remove: (postId) => http.delete(`/mates/${postId}`), // C6
  regionCounts: (size = 5) => http.get('/mates/region-counts', { params: { size } }), // C13
}

export const commentApi = {
  list: (postId, params) => http.get(`/mates/${postId}/comments`, { params }), // C10
  create: (postId, body) => http.post(`/mates/${postId}/comments`, body), // C11
  remove: (postId, commentId) => http.delete(`/mates/${postId}/comments/${commentId}`), // C12
}

export const applicationApi = {
  apply: (postId, body) => http.post(`/mates/${postId}/apply`, body), // D1
  sent: (params) => http.get('/mates/applications/sent', { params }), // D2
  cancel: (applicationId) => http.post(`/mates/applications/${applicationId}/cancel`), // D3
}

export const matchResultApi = {
  click: (resultId) => http.post(`/match/results/${resultId}/click`), // E4
}

/** LLM 을 쓰는 동행 찾기. 문장에서 조건 뽑기(E1)와 추천 이유 설명(E3). 둘 다 응답까지 몇 초 걸릴 수 있다. */
export const matchAiApi = {
  criteria: (queryText) =>
    http.post('/match/criteria', { queryText, timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone }, { timeout: 30000 }), // E1
  explain: (runId, resultIds) =>
    http.post(`/match/runs/${runId}/explanations`, resultIds ? { resultIds } : {}, { timeout: 30000 }), // E3
}
