/** 비밀번호 규칙. 서버 JoinRequest.PASSWORD_PATTERN 과 같다 (회원가입 화면과 같은 규칙). */
export const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d)(?=.*[^A-Za-z\d\s])\S{8,20}$/
export const PASSWORD_HINT = '8~20자, 영문·숫자·특수문자를 모두 넣어 주세요'

/** 새 비밀번호와 확인 칸을 보고 고칠 점을 돌려준다. 문제가 없으면 빈 문자열. */
export function checkNewPassword(password, again) {
  if (!PASSWORD_RULE.test(password)) return PASSWORD_HINT
  if (password !== again) return '새 비밀번호가 서로 달라요'
  return ''
}
