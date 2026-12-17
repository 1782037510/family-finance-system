import request, { ensureBlob, saveBlob } from './request'

export interface AttachmentVO {
  id: number
  businessType: string
  businessId: number
  fileName: string
  fileUrl: string
  fileSize: number
  contentType: string
  createTime: string
}

export interface ApiRes<T> {
  code: number
  msg: string
  data: T
}

/** 上传票据（businessType: bill=账单 / reimbursement=报销） */
export function uploadAttachment(file: File, businessType: string, businessId: number) {
  const fd = new FormData()
  fd.append('file', file)
  fd.append('businessType', businessType)
  fd.append('businessId', String(businessId))
  return request.post<unknown, ApiRes<AttachmentVO>>('/api/attachment/upload', fd)
}

/** 查询某张单据的票据列表 */
export function listAttachments(businessType: string, businessId: number) {
  return request.get<unknown, ApiRes<AttachmentVO[]>>('/api/attachment/list', {
    params: { businessType, businessId }
  })
}

/** 预签名直连地址（10 分钟有效） */
export function getAttachmentUrl(id: number) {
  return request.get<unknown, ApiRes<string>>(`/api/attachment/url/${id}`)
}

/**
 * 后端中转下载：必须走 axios 带 satoken 头，
 * 直接把 href 丢给浏览器会因为缺少鉴权头而 401
 */
export async function downloadAttachment(id: number, fileName: string) {
  const res: any = await request.get(`/api/attachment/download/${id}`, { responseType: 'blob' })
  // 后端「文件不存在 / 无权访问」是 HTTP 200 + JSON 业务码，
  // 不判定内容就会把错误 JSON 存成打不开的「图片」
  const blob = await ensureBlob(res)
  saveBlob(blob, fileName)
}

export function deleteAttachment(id: number) {
  return request.delete<unknown, ApiRes<void>>(`/api/attachment/${id}`)
}
