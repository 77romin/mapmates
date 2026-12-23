import http, { API_BASE } from './http'

/** 화면이 쓰는 API 를 한 곳에 모은다. 이름 옆 주석은 API 명세서의 ID 다. */

export const authApi = {
  join: (body) => http.post('/auth/join', body), // A1
  login: (email, password) => http.post('/auth/login', { email, password }), // A2
  logout: () => http.post('/auth/logout'), // A3
  checkEmail: (email) => http.post('/auth/email/check', { email }), // A16
  sendEmailCode: (email) => http.post('/auth/email/code', { email }), // A18
  verifyEmail: (email, code) => http.post('/auth/email/verify', { email, code }), // A19
  /** 브라우저를 통째로 보낼 주소다. provider 는 google 또는 kakao. */
  socialLoginUrl: (provider) => `${API_BASE}/api/auth/oauth2/${provider}`, // A9
}

export const memberApi = {
  me: () => http.get('/members/me'), // A4
  updateMe: (body) => http.put('/members/me', body), // A5
  withdraw: (confirmText) => http.delete('/members/me', { data: { confirmText } }), // A6
  saveTravelProfile: (body) => http.put('/members/me/profile', body), // A7
  publicProfile: (memberId) => http.get(`/members/${memberId}/profile`), // A8
  checkNickname: (nickname) => http.get('/members/nickname/check', { params: { nickname } }), // A12
  notifications: () => http.get('/members/me/notifications'), // 종 아이콘 알림
  uploadProfileImage: (file) => {
    const form = new FormData()
    form.append('image', file)
    return http.put('/members/me/profile-image', form) // A10
  },
  deleteProfileImage: () => http.delete('/members/me/profile-image'), // A11
  signup: (body) => http.post('/members/me/signup', body), // A17
  block: (memberId) => http.post(`/members/${memberId}/block`), // G2
  unblock: (memberId) => http.delete(`/members/${memberId}/block`), // G3
  blocks: (params) => http.get('/members/me/blocks', { params }), // G4
  passport: () => http.get('/members/me/passport'), // F2
  mileage: (params) => http.get('/members/me/mileage', { params }), // F3
  atlas: () => http.get('/members/me/atlas'), // F4
}

export const companionApi = {
  received: (params) => http.get('/mates/applications/received', { params }), // D4
  accept: (applicationId) => http.post(`/mates/applications/${applicationId}/accept`), // D5
  reject: (applicationId) => http.post(`/mates/applications/${applicationId}/reject`), // D5
  list: (params) => http.get('/mates/companions', { params }), // D6
  cancel: (applicationId) => http.post(`/mates/companions/${applicationId}/cancel`), // D7
  complete: (applicationId) => http.post(`/mates/companions/${applicationId}/complete`), // D8
  review: (applicationId, body) => http.post(`/mates/companions/${applicationId}/reviews`, body), // F1
}

export const matchApi = {
  run: (body) => http.post('/match/runs', body), // E2
}

export const reportApi = {
  create: (body) => http.post('/reports', body), // G1
}

export const adminApi = {
  reports: (params) => http.get('/admin/reports', { params }), // H1
  handleReport: (reportId, body) => http.patch(`/admin/reports/${reportId}`, body), // H2
  reviews: (params) => http.get('/admin/reviews', { params }), // H6
  setReviewStatus: (reviewId, status) => http.patch(`/admin/reviews/${reviewId}`, { status }), // H7
  correctMileage: (body) => http.post('/admin/mileage/corrections', body), // H8
  mileage: (params) => http.get('/admin/mileage', { params }), // H9
  setMemberStatus: (memberId, body) => http.patch(`/admin/members/${memberId}/status`, body), // H10
}
