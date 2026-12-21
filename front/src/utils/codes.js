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
// 등급 이름은 BEGINNER 만 확정됐다. 나머지는 코드 그대로 보여 준다.
const GRADE = { BEGINNER: '새내기 여행자' }

const labelOf = (table) => (code) => table[code] || code || ''
const labelIn = (list) => (code) => list.find((x) => x.code === code)?.label || code || ''

export const applicationStatusLabel = labelOf(APPLICATION_STATUS)
export const reportTargetLabel = labelOf(REPORT_TARGET)
export const reportStatusLabel = labelOf(REPORT_STATUS)
export const accountStatusLabel = labelOf(ACCOUNT_STATUS)
export const gradeLabel = labelOf(GRADE)
export const interestLabel = labelIn(INTERESTS)
export const reportReasonLabel = labelIn(REPORT_REASONS)
