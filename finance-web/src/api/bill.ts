import request, { ensureBlob, saveBlob } from './request'
import type {
  ApiResult,
  BillCreateForm,
  BillQuery,
  BillSummary,
  BillVO,
  PageResult
} from './types'

export function createBill(data: BillCreateForm) {
  return request.post<unknown, ApiResult<BillVO>>('/api/bill', data)
}

/** 修改账单：分类 / 金额 / 支付方式 / 备注 / 时间，后端会重新做预算校验 */
export function updateBill(id: number, data: BillCreateForm) {
  return request.put<unknown, ApiResult<BillVO>>(`/api/bill/${id}`, data)
}

export function pageBill(params: BillQuery) {
  return request.get<unknown, ApiResult<PageResult<BillVO>>>('/api/bill/page', { params })
}

export function deleteBill(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/api/bill/${id}`)
}

export function summaryBill(params: { bookId: number; month: string }) {
  return request.get<unknown, ApiResult<BillSummary>>('/api/bill/summary', { params })
}

/**
 * 从 Content-Disposition 解析文件名，兼容 RFC 5987 的 filename* 和普通 filename=
 */
function parseFilename(disposition: string): string {
  if (!disposition) return ''
  const star = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
  if (star?.[1]) {
    try {
      return decodeURIComponent(star[1])
    } catch {
      return star[1]
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(disposition)
  if (plain?.[1]) {
    try {
      return decodeURIComponent(plain[1].replace(/\+/g, ' '))
    } catch {
      return plain[1]
    }
  }
  return ''
}

/**
 * 导出 Excel
 * <p>
 * 1. 文件名以后端 Content-Disposition 为准，不在前端写死；
 * 2. 后端返回的如果是 JSON 错误体（业务异常仍是 200），必须当成失败抛出去，
 *    而不是把错误 JSON 存成 .xlsx 还提示“导出完成”。
 */
export async function exportBill(params: BillQuery) {
  const response: any = await request.get('/api/bill/export', {
    params,
    responseType: 'blob'
  })

  // 判定交给公共方法：JSON 错误体（业务异常仍是 HTTP 200）和空文件都会抛错，
  // 不会把错误提示存成 .xlsx 还提示「导出完成」
  const blob = await ensureBlob(response)

  const headers = response?.headers || {}
  const disposition = headers['content-disposition'] || headers['Content-Disposition'] || ''
  const fileName = parseFilename(String(disposition)) || '账单明细.xlsx'

  saveBlob(blob, fileName)
}