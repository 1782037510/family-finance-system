/**
 * 金额格式化：全站唯一入口，避免同一个系统里出现三种金额写法
 * 统一规则：两位小数 + 千分位 + 不带货币符号（符号由调用处统一加 ¥）
 */
export function formatMoney(value: number | string | null | undefined): string {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return '0.00'
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

/** 带 ¥ 前缀的金额 */
export function yuan(value: number | string | null | undefined): string {
  return `¥ ${formatMoney(value)}`
}

/** 本地时区的当前月份，格式 YYYY-MM（不能用 toISOString，那是 UTC） */
export function localMonth(date: Date = new Date()): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}`
}