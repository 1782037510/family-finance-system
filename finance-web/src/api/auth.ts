import request from './request'
import type { ApiResult, UserInfo } from './types'

export function login(data: { username: string; password: string }) {
  return request.post<unknown, ApiResult<UserInfo>>('/api/auth/login', data)
}

export function getMe() {
  return request.get<unknown, ApiResult<UserInfo>>('/api/auth/me')
}

export function logout() {
  return request.post<unknown, ApiResult<void>>('/api/auth/logout')
}
