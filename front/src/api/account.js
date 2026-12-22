import http from './http'

/** 비밀번호 변경·찾기(A13~A15)와 관리자 배치 관리(H3~H5). 이름 옆 주석은 API 명세서의 ID 다. */

export const passwordApi = {
  // 소셜로만 가입해 비밀번호가 없으면 currentPassword 는 null 로 보낸다
  change: (currentPassword, newPassword) => http.put('/members/me/password', { currentPassword, newPassword }), // A13
  requestReset: (email) => http.post('/auth/password/reset-request', { email }), // A14
  reset: (token, newPassword) => http.post('/auth/password/reset', { token, newPassword }), // A15
}

export const adminBatchApi = {
  jobs: () => http.get('/admin/batch/jobs'), // H3
  executions: (params) => http.get('/admin/batch/executions', { params }), // H4
  run: (jobName) => http.post(`/admin/batch/jobs/${jobName}/run`), // H5
}
