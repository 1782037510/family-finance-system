import request from './request'
import type { AccountBook, AccountBookSaveForm, ApiResult, Category } from './types'

export function listBooks() {
  return request.get<unknown, ApiResult<AccountBook[]>>('/api/book/list')
}

export function listAllBooks() {
  return request.get<unknown, ApiResult<AccountBook[]>>('/api/book/all')
}

export function createBook(data: AccountBookSaveForm) {
  return request.post<unknown, ApiResult<number>>('/api/book', data)
}

export function updateBook(id: number, data: AccountBookSaveForm) {
  return request.put<unknown, ApiResult<void>>(`/api/book/${id}`, data)
}

export function deleteBook(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/api/book/${id}`)
}

export function listCategories(bookId: number, type?: number) {
  return request.get<unknown, ApiResult<Category[]>>('/api/category/list', {
    params: { bookId, type }
  })
}
