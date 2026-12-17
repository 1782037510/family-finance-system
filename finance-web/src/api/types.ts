export interface MenuItem {
  id: number
  name: string
  path: string
  icon: string
  parentId: number
  sort: number
  children: MenuItem[]
}

export interface UserInfo {
  token?: string
  userId: number
  username: string
  nickname: string
  roleId: number
  roleName: string
  roleKey: string
  dataScope: number
  permissions: string[]
  menus: MenuItem[]
}

export interface ApiResult<T> {
  code: number
  msg: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
  pages: number
}

export interface AccountBook {
  id: number
  bookName: string
  status: number
  createUserId?: number
  remark?: string
}

export interface Category {
  id: number
  bookId: number
  categoryName: string
  type: number
  budgetAmount: number
}

export interface BillVO {
  id: number
  billNo: string
  bookId: number
  bookName: string
  categoryId: number
  categoryName: string
  amount: number
  type: number
  payType: string
  remark: string
  userId: number
  userName: string
  billTime: string
  createTime: string
}

export interface BillCreateForm {
  bookId: number | undefined
  categoryId: number | undefined
  amount: number | undefined
  type: number
  payType: string
  remark: string
  billTime: string
}

export interface BillQuery {
  bookId?: number
  categoryId?: number
  type?: number
  startTime?: string
  endTime?: string
  pageNum?: number
  pageSize?: number
}

export interface CategoryStat {
  name: string
  amount: number
}

export interface BillSummary {
  income: number
  expense: number
  balance: number
  categoryStats: CategoryStat[]
}

/* ------------------------ 分类预算 ------------------------ */

export interface CategoryBudget {
  categoryId: number
  categoryName: string
  type: number
  budgetAmount: number
  usedAmount: number
  remainAmount: number | null
  usagePercent: number | null
  exceeded: boolean
}

export interface CategorySaveForm {
  bookId: number | undefined
  categoryName: string
  type: number
  budgetAmount: number | undefined
}

/* ------------------------ 账套管理 ------------------------ */

export interface AccountBookSaveForm {
  bookName: string
  remark: string
  status: number
}

/* ------------------------ 报销 ------------------------ */

export interface ReimbursementVO {
  id: number
  reimbNo: string
  bookId: number
  bookName: string
  categoryId: number
  categoryName: string
  amount: number
  reason: string
  status: number
  statusName: string
  rejectMsg: string
  userId: number
  userName: string
  auditUser: number
  auditUserName: string
  auditTime: string
  createTime: string
}

export interface ReimbursementForm {
  bookId: number | undefined
  categoryId: number | undefined
  amount: number | undefined
  reason: string
}

export interface ReimbursementQuery {
  bookId?: number
  status?: number
  pageNum?: number
  pageSize?: number
}

/* ------------------------ 报表 ------------------------ */

export interface TrendPoint {
  month: string
  income: number
  expense: number
  balance: number
}

/* ------------------------ 系统管理 ------------------------ */

export interface UserAdmin {
  id: number
  username: string
  nickname: string
  roleId: number
  roleName: string
  status: number
  loginFailCount: number
  lockUntil: string
  createTime: string
}

export interface UserSaveForm {
  username: string
  nickname: string
  roleId: number | undefined
  status: number
  password?: string
}

export interface RoleVO {
  id: number
  roleName: string
  roleKey: string
  dataScope: number
  permCount: number
}

export interface RoleSaveForm {
  roleName: string
  roleKey: string
  dataScope: number
}

export interface OperateLogVO {
  id: number
  userId: number
  username: string
  ip: string
  businessType: string
  operateType: string
  beforeData: string
  afterData: string
  traceId: string
  operateTime: string
}

export interface PermissionNode {
  id: number
  permName: string
  permKey: string
  type: number
  parentId: number
  sort: number
  children: PermissionNode[]
}
