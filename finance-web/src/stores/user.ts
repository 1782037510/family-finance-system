import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { login as loginApi, logout as logoutApi } from '@/api/auth'
import type { UserInfo } from '@/api/types'

const TOKEN_KEY = 'finance_token'
const USER_KEY = 'finance_user'
/** 本地缓存格式版本：后端文案/编码修复后自增，旧缓存自动失效，避免菜单昵称停留在旧数据 */
const CACHE_VER_KEY = 'finance_cache_ver'
const CACHE_VER = '2'

function purgeStaleCache() {
  if (localStorage.getItem(CACHE_VER_KEY) !== CACHE_VER) {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    localStorage.setItem(CACHE_VER_KEY, CACHE_VER)
  }
}

purgeStaleCache()

function readUser(): UserInfo | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as UserInfo) : null
  } catch {
    return null
  }
}

/**
 * 用户状态：token、用户信息、菜单、权限
 * 全部持久化到 localStorage，刷新页面不丢登录态
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const userInfo = ref<UserInfo | null>(readUser())

  const menus = computed(() => userInfo.value?.menus || [])
  const permissions = computed(() => userInfo.value?.permissions || [])
  const nickname = computed(() => userInfo.value?.nickname || '未登录')
  const roleName = computed(() => userInfo.value?.roleName || '')

  function setToken(value: string) {
    token.value = value
    localStorage.setItem(TOKEN_KEY, value)
  }

  function setUserInfo(value: UserInfo) {
    userInfo.value = value
    localStorage.setItem(USER_KEY, JSON.stringify(value))
  }

  function clear() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  async function login(username: string, password: string) {
    const res = await loginApi({ username, password })
    setToken(res.data.token || '')
    setUserInfo(res.data)
    return res.data
  }

  async function logout() {
    try {
      await logoutApi()
    } catch {
      // 后端异常也要清理本地状态
    }
    clear()
  }

  /**
   * 按钮级权限判断：用于 v-if 控制按钮显隐
   */
  function hasPermission(code: string) {
    return permissions.value.includes(code)
  }

  return {
    token,
    userInfo,
    menus,
    permissions,
    nickname,
    roleName,
    login,
    logout,
    clear,
    setToken,
    setUserInfo,
    hasPermission
  }
})
