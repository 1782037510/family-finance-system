import request from './request'
import type {
  ApiResult,
  OperateLogVO,
  PageResult,
  PermissionNode,
  RoleSaveForm,
  RoleVO,
  UserAdmin,
  UserSaveForm
} from './types'

/* ------------------------ 用户管理 ------------------------ */

export function pageUsers(params: { keyword?: string; pageNum?: number; pageSize?: number }) {
  return request.get<unknown, ApiResult<PageResult<UserAdmin>>>('/api/system/user/page', { params })
}

export function createUser(data: UserSaveForm) {
  return request.post<unknown, ApiResult<number>>('/api/system/user', data)
}

export function updateUser(id: number, data: UserSaveForm) {
  return request.put<unknown, ApiResult<void>>(`/api/system/user/${id}`, data)
}

export function deleteUser(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/api/system/user/${id}`)
}

export function resetPassword(id: number) {
  return request.post<unknown, ApiResult<void>>(`/api/system/user/${id}/reset-password`)
}

/* ------------------------ 角色管理 ------------------------ */

export function listRoles() {
  return request.get<unknown, ApiResult<RoleVO[]>>('/api/system/role/list')
}

export function rolePermissions(roleId: number) {
  return request.get<unknown, ApiResult<number[]>>(`/api/system/role/${roleId}/permissions`)
}

export function permissionTree() {
  return request.get<unknown, ApiResult<PermissionNode[]>>('/api/system/permission/tree')
}

export function assignPermissions(roleId: number, permIds: number[]) {
  return request.put<unknown, ApiResult<void>>(`/api/system/role/${roleId}/permissions`, permIds)
}

export function createRole(data: RoleSaveForm) {
  return request.post<unknown, ApiResult<number>>('/api/system/role', data)
}

export function updateRole(id: number, data: RoleSaveForm) {
  return request.put<unknown, ApiResult<void>>(`/api/system/role/${id}`, data)
}

/* ------------------------ 审计日志 ------------------------ */

export function pageLogs(params: {
  username?: string
  businessType?: string
  startTime?: string
  endTime?: string
  pageNum?: number
  pageSize?: number
}) {
  return request.get<unknown, ApiResult<PageResult<OperateLogVO>>>('/api/system/log/page', { params })
}
