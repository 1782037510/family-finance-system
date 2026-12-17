import axios, { type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'

const TOKEN_KEY = 'finance_token'

/**
 * 统一 Axios 封装
 * 1. 请求自动带 satoken（与后端 sa-token 配置的 token-name 一致）
 * 2. 响应统一解包 R<T>，业务错误弹提示
 * 3. 401 自动清理登录态并跳登录页
 * 4. 提示只弹一次：页面 catch 里用 isNotified() 判断，避免「拦截器弹一遍、页面再弹一遍」
 */
const service = axios.create({
  baseURL: '',
  timeout: 20000
})

/** 已被拦截器提示过的错误打标记，页面层就不再重复弹 */
const NOTIFIED = '__notified'

function notify(error: any, msg: string) {
  ElMessage.error(msg)
  if (error && typeof error === 'object') {
    error[NOTIFIED] = true
  }
}

export function isNotified(error: any): boolean {
  return !!(error && error[NOTIFIED])
}

/** 页面 catch 用：拦截器没提示过的错误才提示，保证一句话只弹一次 */
export function toastError(error: any, fallback = '操作失败') {
  if (isNotified(error)) {
    return
  }
  ElMessage.error(error?.message || fallback)
}

/** 二进制响应里的错误体（后端返回 JSON 而不是文件时），读出来给用户看 */
export async function readBlobError(data: any): Promise<string> {
  if (!(data instanceof Blob)) {
    return ''
  }
  try {
    const text = await data.text()
    const json = JSON.parse(text)
    return json.msg || json.message || ''
  } catch {
    return ''
  }
}

/**
 * blob 请求的成功判定：后端出错时 HTTP 可能仍是 200，body 却是 JSON。
 * 所以不能只看 HTTP 状态，必须看响应体到底是文件还是错误提示。
 */
export async function ensureBlob(response: AxiosResponse): Promise<Blob> {
  const data = response.data
  if (!(data instanceof Blob)) {
    throw new Error('服务端未返回文件')
  }
  const contentType = response.headers['content-type'] || data.type || ''
  if (contentType.includes('application/json')) {
    const msg = await readBlobError(data) || '下载失败'
    const error = new Error(msg)
    notify(error, msg)
    throw error
  }
  if (data.size === 0) {
    const error = new Error('服务端返回了空文件，请稍后重试')
    notify(error, error.message)
    throw error
  }
  return data
}

/** 把 blob 存成本地文件 */
export function saveBlob(blob: Blob, fileName: string) {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

service.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers['satoken'] = token
  }
  return config
})

service.interceptors.response.use(
  (response: AxiosResponse) => {
    // 文件下载（Excel / 票据）交给调用方用 ensureBlob 判定内容
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code === 200) {
      return res
    }
    if (res.code === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem('finance_user')
      ElMessage.error('登录已失效，请重新登录')
      window.location.href = '/login'
      return Promise.reject(new Error(res.msg))
    }
    const error = new Error(res.msg || '请求失败')
    notify(error, error.message)
    return Promise.reject(error)
  },
  async (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem('finance_user')
      ElMessage.error('登录已失效，请重新登录')
      window.location.href = '/login'
      return Promise.reject(error)
    }
    // 403/500 且响应是 blob 时，真正的业务提示在文件流里，读出来再用
    let msg = error.response?.data?.msg
    if (!msg && error.response?.data instanceof Blob) {
      msg = await readBlobError(error.response.data)
    }
    if (!msg) {
      msg = error.response?.status === 403
        ? '没有操作权限，请联系管理员'
        : error.message || '网络异常'
    }
    notify(error, msg)
    return Promise.reject(error)
  }
)

export default service
