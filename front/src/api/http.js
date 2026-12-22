import axios from 'axios'

export const API_BASE = import.meta.env.VITE_API_BASE || 'http://localhost:8080'

const TOKEN_KEY = 'mm_token'
/** 서버가 준 /images/... 경로를 브라우저가 불러올 수 있는 주소로 바꾼다. */
export const imageUrl = (path) => (path && path.startsWith('/') ? API_BASE + path : path || '')

export const getToken = () => localStorage.getItem(TOKEN_KEY)
export const setToken = (token) => (token ? localStorage.setItem(TOKEN_KEY, token) : localStorage.removeItem(TOKEN_KEY))

/** 로그인이 풀렸을 때 부를 함수. 로그인 상태(store)가 등록한다. 계정이 정지돼 풀린 것이면 'ACCOUNT_SUSPENDED' 를 넘긴다. */
let onSessionExpired = () => {}
export const setSessionExpiredHandler = (handler) => (onSessionExpired = handler)

// 지도는 3초, LLM 은 10초가 기준이다 (개발 컨벤션). 일반 요청은 10초로 둔다.
const http = axios.create({ baseURL: API_BASE + '/api', timeout: 10000 })

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

/**
 * 성공하면 응답 본문만 돌려준다.
 * 실패하면 Error 에 서버의 code, status, 나머지 본문(data)을 실어 던진다. 화면은 code 로 분기한다 (D29).
 */
http.interceptors.response.use(
  (res) => res.data,
  (err) => {
    const status = err.response?.status
    const data = err.response?.data || {}
    // 로그인한 뒤에 계정이 정지되면 서버가 모든 요청을 403 ACCOUNT_SUSPENDED 로 막는다
    if ((status === 401 || data.code === 'ACCOUNT_SUSPENDED') && getToken()) onSessionExpired(data.code)
    const message = data.message || (err.response ? '요청을 처리하지 못했어요' : '서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요')
    return Promise.reject(Object.assign(new Error(message), { status, code: data.code, data }))
  },
)

export default http
