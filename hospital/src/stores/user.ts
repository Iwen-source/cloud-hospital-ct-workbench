import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { UserType } from '../types'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref<any>(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  const isLoggedIn = computed(() => !!token.value)
  const userType = computed<UserType | null>(() => userInfo.value?.userType || null)
  const doctorType = computed<string | null>(() => userInfo.value?.doctorType || null)
  const userName = computed(() => userInfo.value?.realName || userInfo.value?.username || '')

  function setLogin(tokenValue: string, info: any) {
    token.value = tokenValue
    userInfo.value = info
    localStorage.setItem('token', tokenValue)
    localStorage.setItem('userInfo', JSON.stringify(info))
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  return {
    token,
    userInfo,
    isLoggedIn,
    userType,
    doctorType,
    userName,
    setLogin,
    logout
  }
})
