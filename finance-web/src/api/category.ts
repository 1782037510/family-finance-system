import request from './request'
import type { ApiResult, CategoryBudget, CategorySaveForm } from './types'

export function budgetUsage(bookId: number, month?: string) {
  return request.get<unknown, ApiResult<CategoryBudget[]>>('/api/category/budget-usage', {
    params: { bookId, month }
  })
}

export function createCategory(data: CategorySaveForm) {
  return request.post<unknown, ApiResult<number>>('/api/category', data)
}

export function updateCategory(id: number, data: CategorySaveForm) {
  return request.put<unknown, ApiResult<void>>(`/api/category/${id}`, data)
}

export function deleteCategory(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/api/category/${id}`)
}
