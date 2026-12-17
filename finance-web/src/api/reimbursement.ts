import request from './request'
import type {
  ApiResult,
  PageResult,
  ReimbursementForm,
  ReimbursementQuery,
  ReimbursementVO
} from './types'

export function createReimbursement(data: ReimbursementForm) {
  return request.post<unknown, ApiResult<ReimbursementVO>>('/api/reimbursement', data)
}

export function pageReimbursement(params: ReimbursementQuery) {
  return request.get<unknown, ApiResult<PageResult<ReimbursementVO>>>('/api/reimbursement/page', {
    params
  })
}

export function auditReimbursement(id: number, pass: boolean, rejectMsg?: string) {
  return request.post<unknown, ApiResult<void>>(`/api/reimbursement/${id}/audit`, { pass, rejectMsg })
}

export function cancelReimbursement(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/api/reimbursement/${id}`)
}
