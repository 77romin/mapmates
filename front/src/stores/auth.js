import { defineStore } from 'pinia'
import { authApi } from '@/api'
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

/** 로그인 상태. member 는 { id, nickname, profileImageUrl, role } 다. */
export const useAuthStore = defineStore('auth', {
  state: () => ({ member: savedMember() }),
  getters: {
    isLogin: (s) => !!s.member,
    isAdmin: (s) => s.member?.role === 'ADMIN',
  },
  actions: {
    /** 로그인 응답 전체를 돌려준다. needsTravelProfile 이면 화면이 성향 입력으로 안내한다. */
    async login(email, password) {
      const res = await authApi.login(email, password)
      setToken(res.token)
      this.setMember(res.member)
      return res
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
