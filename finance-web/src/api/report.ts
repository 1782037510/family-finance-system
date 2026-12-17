import request from './request'
import type { ApiResult, BillSummary, TrendPoint } from './types'

export function monthlyTrend(bookId: number, months = 6) {
  return request.get<unknown, ApiResult<TrendPoint[]>>('/api/report/trend', {
    params: { bookId, months }
  })
}

export function reportSummary(bookId: number, month?: string) {
  return request.get<unknown, ApiResult<BillSummary>>('/api/report/summary', {
    params: { bookId, month }
  })
}
