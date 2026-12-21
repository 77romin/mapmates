import { defineStore } from 'pinia'
import { authApi, memberApi } from '@/api'
import { getToken, setToken } from '@/api/http'

const MEMBER_KEY = 'mm_member'

function savedMember() {
  if (!getToken()) return null
  try {
    return JSON.parse(localStorage.getItem(MEMBER_KEY))
  } catch {
    return null
  }
}

/**
 * 로그인 상태. member 는 { id, nickname, profileImageUrl, role, needsProfile } 다.
 * needsProfile 은 소셜 로그인으로 들어와 아직 가입을 마무리하지 않았다는 뜻이다.
 */
export const useAuthStore = defineStore('auth', {
  state: () => ({ member: savedMember() }),
  getters: {
    isLogin: (s) => !!s.member,
    isAdmin: (s) => s.member?.role === 'ADMIN',
    needsSignup: (s) => !!s.member?.needsProfile,
  },
  actions: {
    /** 로그인 응답 전체를 돌려준다. needsTravelProfile 이면 화면이 성향 입력으로 안내한다. */
    async login(email, password) {
      const res = await authApi.login(email, password)
      setToken(res.token)
      this.setMember(res.member)
      return res
    },
    /** 소셜 로그인으로 받은 토큰으로 로그인한다. 내 정보(A4) 응답을 돌려준다. */
    async loginWithToken(token) {
      setToken(token)
      return this.refresh()
    },
    /** 서버의 내 정보로 로그인 상태를 다시 맞춘다. */
    async refresh() {
      const me = await memberApi.me()
      this.setMember({ id: me.id, nickname: me.nickname, profileImageUrl: me.profileImageUrl, role: me.role, needsProfile: me.needsProfile })
      return me
    },
    setMember(member) {
      this.member = member
      localStorage.setItem(MEMBER_KEY, JSON.stringify(member))
    },
    /** 서버 호출 없이 이 브라우저의 로그인 정보만 지운다. */
    clear() {
      setToken(null)
      localStorage.removeItem(MEMBER_KEY)
      this.member = null
    },
    async logout() {
      try {
        await authApi.logout()
      } catch {
        // 서버 응답과 상관없이 이 브라우저에서는 로그아웃한다
      }
      this.clear()
    },
  },
})
