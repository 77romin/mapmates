/** 서버 코드 값(대문자 영어)을 화면 문구로 바꾸는 표. 코드 목록은 API 명세서와 LLM 설계 1-6 을 따른다. */

export const INTERESTS = [
  { code: 'PHOTOGRAPHY', label: '사진' },
  { code: 'FOOD', label: '맛집' },
  { code: 'NATURE', label: '자연' },
  { code: 'CULTURE', label: '문화·역사' },
  { code: 'SHOPPING', label: '쇼핑' },
  { code: 'ACTIVITY', label: '액티비티' },
  { code: 'CAFE', label: '카페' },
  { code: 'NIGHTLIFE', label: '밤 문화' },
  { code: 'RELAXATION', label: '휴식' },
]

export const PACES = [
  { value: 1, label: '아주 여유롭게' },
  { value: 2, label: '여유롭게' },
  { value: 3, label: '보통' },
  { value: 4, label: '부지런히' },
  { value: 5, label: '아주 부지런히' },
]

export const GENDERS = [
  { code: 'FEMALE', label: '여성' },
  { code: 'MALE', label: '남성' },
  { code: 'OTHER', label: '기타' },
]

export const AGREEMENTS = [
  { code: 'TERMS', label: '이용약관 동의', required: true },
  { code: 'PRIVACY', label: '개인정보 수집·이용 동의', required: true },
  { code: 'AGE14', label: '만 14세 이상입니다', required: true },
  { code: 'MARKETING', label: '여행 소식·혜택 알림 받기', required: false },
]

export const REPORT_REASONS = [
  { code: 'FAKE_PROFILE', label: '허위 프로필' },
  { code: 'HARASSMENT', label: '괴롭힘·원치 않는 연락' },
  { code: 'NO_SHOW', label: '약속에 나오지 않음' },
  { code: 'ABUSE', label: '욕설·비방' },
  { code: 'OTHER', label: '기타' },
]

/** 검색할 수 있는 여행지. 기간의 하루는 이 시간대의 0시부터 다음 날 0시까지다. */
export const COUNTRIES = [
  { code: 'KR', label: '한국', timeZone: 'Asia/Seoul' },
  { code: 'JP', label: '일본', timeZone: 'Asia/Tokyo' },
  { code: 'TW', label: '대만', timeZone: 'Asia/Taipei' },
  { code: 'TH', label: '태국', timeZone: 'Asia/Bangkok' },
  { code: 'VN', label: '베트남', timeZone: 'Asia/Ho_Chi_Minh' },
  { code: 'FR', label: '프랑스', timeZone: 'Europe/Paris' },
  { code: 'IT', label: '이탈리아', timeZone: 'Europe/Rome' },
]

/** 추천 근거의 이유 코드. 모르는 항목(…_UNKNOWN)은 화면에 보이지 않는다. kind 는 맞음(match) 또는 다름(diff). */
export const REASONS = {
  PACE_MATCH: { kind: 'match', label: '여행 속도가 비슷해요' },
  PACE_DIFF: { kind: 'diff', label: '여행 속도가 달라요' },
  BUDGET_IN_RANGE: { kind: 'match', label: '비용이 예산 안이에요' },
  BUDGET_OVER: { kind: 'diff', label: '비용이 바라는 예산보다 많아요' },
  BUDGET_UNDER: { kind: 'diff', label: '비용이 바라는 예산보다 적어요' },
  INTEREST_ALL: { kind: 'match', label: '바라는 관심사가 모두 맞아요' },
  INTEREST_SOME: { kind: 'match', label: '바라는 관심사가 일부 맞아요' },
  INTEREST_NONE: { kind: 'diff', label: '바라는 관심사와 달라요' },
  START_TIME_MATCH: { kind: 'match', label: '시작 시간이 맞아요' },
  START_TIME_DIFF: { kind: 'diff', label: '시작 시간이 달라요' },
}

// 소셜 로그인이 실패해 돌아왔을 때 보여 줄 문구. 서버는 코드만 준다 (A9-1).
const SOCIAL_LOGIN_ERRORS = {
  OAUTH_PROVIDER_UNSUPPORTED: '지원하지 않는 로그인 방식이에요',
  OAUTH_NOT_CONFIGURED: '아직 준비되지 않은 로그인 방식이에요',
  OAUTH_CANCELLED: '로그인을 취소했어요',
  OAUTH_STATE_INVALID: '로그인 요청이 만료됐어요. 다시 시도해 주세요',
  OAUTH_FAILED: '로그인하지 못했어요. 잠시 뒤 다시 시도해 주세요',
  EMAIL_DUPLICATED: '이미 이메일로 가입한 계정이에요. 이메일과 비밀번호로 로그인해 주세요',
  ACCOUNT_SUSPENDED: '이용이 정지된 계정이에요',
  ACCOUNT_WITHDRAWN: '탈퇴한 계정이에요',
}
export const socialLoginError = (code) => SOCIAL_LOGIN_ERRORS[code] || '로그인하지 못했어요. 다시 시도해 주세요'

const APPLICATION_STATUS = {
  PENDING: '대기 중',
  ACCEPTED: '확정',
  REJECTED: '거절함',
  CANCELED: '취소됨',
  EXPIRED: '기한 지남',
  COMPLETED: '완료',
  NOT_COMPLETED: '완료 안 됨',
}

const REPORT_TARGET = { MEMBER: '회원', REVIEW: '평가', COMMENT: '댓글' }
const REPORT_STATUS = { RECEIVED: '접수', DONE: '처리 완료' }
const ACCOUNT_STATUS = { ACTIVE: '정상', SUSPENDED: '정지', WITHDRAWN: '탈퇴' }
// 등급 이름은 BEGINNER 만 확정됐다. 나머지는 임시 이름이다.
const GRADE = { BEGINNER: '새내기 여행자', EXPLORER: '탐험가', PATHFINDER: '길잡이', NAVIGATOR: '항해사' }

const labelOf = (table) => (code) => table[code] || code || ''
const labelIn = (list) => (code) => list.find((x) => x.code === code)?.label || code || ''

export const applicationStatusLabel = labelOf(APPLICATION_STATUS)
export const reportTargetLabel = labelOf(REPORT_TARGET)
export const reportStatusLabel = labelOf(REPORT_STATUS)
export const accountStatusLabel = labelOf(ACCOUNT_STATUS)
export const gradeLabel = labelOf(GRADE)
export const socialProviderLabel = labelOf({ GOOGLE: '구글', KAKAO: '카카오' })
export const interestLabel = labelIn(INTERESTS)
export const reportReasonLabel = labelIn(REPORT_REASONS)
