<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, Download, Search, RefreshLeft, Paperclip, Upload, Edit } from '@element-plus/icons-vue'
import { listBooks, listCategories } from '@/api/book'
import { createBill, deleteBill, exportBill, pageBill, updateBill } from '@/api/bill'
import {
  getAttachmentUrl,
  deleteAttachment,
  downloadAttachment,
  listAttachments,
  uploadAttachment,
  type AttachmentVO
} from '@/api/attachment'
import { yuan, formatMoney } from '@/utils/format'
import { toastError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import type { AccountBook, BillCreateForm, BillQuery, BillVO, Category } from '@/api/types'

const store = useUserStore()

const books = ref<AccountBook[]>([])
const categories = ref<Category[]>([])
const list = ref<BillVO[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const exporting = ref(false)
const dialogVisible = ref(false)
const dateRange = ref<string[]>([])

// ---- 票据附件 ----
const attachVisible = ref(false)
const attachBill = ref<BillVO | null>(null)
const attachList = ref<AttachmentVO[]>([])
const attachLoading = ref(false)
const uploading = ref(false)
/** 图片类票据的预览地址（预签名，10 分钟有效） */
const attachThumbs = ref<Record<number, string>>({})
/** 编辑中的账单 id，null 表示新增 */
const editingId = ref<number | null>(null)
const ACCEPT = ['image/jpeg', 'image/png', 'image/jpg', 'application/pdf',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  'application/vnd.ms-excel']
const MAX_SIZE = 10 * 1024 * 1024

const query = reactive<BillQuery>({
  bookId: undefined,
  type: undefined,
  pageNum: 1,
  pageSize: 10
})

const formRef = ref<FormInstance>()
const form = reactive<BillCreateForm>({
  bookId: undefined,
  categoryId: undefined,
  amount: undefined,
  type: 2,
  payType: '微信',
  remark: '',
  billTime: ''
})

const formRules = {
  bookId: [{ required: true, message: '请选择账套', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  amount: [{ required: true, message: '请输入金额', trigger: 'blur' }],
  billTime: [{ required: true, message: '请选择收支时间', trigger: 'change' }]
}

async function loadBooks() {
  const res = await listBooks()
  books.value = res.data || []
  if (books.value.length && !query.bookId) {
    query.bookId = books.value[0].id
  }
}

async function loadCategories(bookId: number | undefined, type: number) {
  if (!bookId) {
    categories.value = []
    return
  }
  const res = await listCategories(bookId, type)
  categories.value = res.data || []
}

async function loadList() {
  loading.value = true
  try {
    const res = await pageBill(query)
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function syncDateRange() {
  if (dateRange.value && dateRange.value.length === 2) {
    query.startTime = `${dateRange.value[0]}T00:00:00`
    query.endTime = `${dateRange.value[1]}T23:59:59`
  } else {
    delete query.startTime
    delete query.endTime
  }
}

function handleSearch() {
  syncDateRange()
  query.pageNum = 1
  loadList()
}

function handleReset() {
  query.bookId = books.value.length ? books.value[0].id : undefined
  query.type = undefined
  query.pageNum = 1
  dateRange.value = []
  syncDateRange()
  loadList()
}

function openDialog() {
  editingId.value = null
  Object.assign(form, {
    bookId: query.bookId,
    categoryId: undefined,
    amount: undefined,
    type: 2,
    payType: '微信',
    remark: '',
    billTime: formatNow()
  })
  loadCategories(form.bookId, form.type)
  dialogVisible.value = true
}

/** 修改已有账单：回填原值，保存时走 PUT */
function openEdit(row: BillVO) {
  editingId.value = row.id
  Object.assign(form, {
    bookId: row.bookId,
    categoryId: row.categoryId,
    amount: Number(row.amount),
    type: row.type,
    payType: row.payType,
    remark: row.remark || '',
    billTime: String(row.billTime).replace('T', ' ').slice(0, 19)
  })
  loadCategories(form.bookId, form.type)
  dialogVisible.value = true
}

function formatNow() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:00`
}

async function handleSave() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const payload = {
      ...form,
      // 后端 LocalDateTime 使用 ISO 格式（日期与时间之间用 T）
      billTime: (form.billTime || '').replace(' ', 'T')
    }
    if (editingId.value) {
      await updateBill(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createBill(payload)
      ElMessage.success('记账成功')
    }
    dialogVisible.value = false
    query.pageNum = 1
    await loadList()
  } catch {
    // 预算超限等业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: BillVO) {
  try {
    await ElMessageBox.confirm(`确定作废单号 ${row.billNo} 吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteBill(row.id)
  ElMessage.success('已作废')
  await loadList()
}

// ---------- 票据附件 ----------
function formatSize(bytes: number) {
  if (!bytes) return '0 B'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

async function loadAttachments() {
  if (!attachBill.value) return
  attachLoading.value = true
  try {
    const res = await listAttachments('bill', attachBill.value.id)
    attachList.value = res.data || []
    await loadThumbs()
  } finally {
    attachLoading.value = false
  }
}

/** 图片类票据取预签名地址做缩略图，pdf / excel 不取，避免无谓请求 */
/** 有些票据的 contentType 被存成 octet-stream，退回按扩展名判断，避免预览列空着 */
function isImageFile(a: AttachmentVO) {
  if ((a.contentType || '').startsWith('image/')) return true
  return /\.(jpe?g|png|gif|webp|bmp)$/i.test(a.fileName || '')
}

async function loadThumbs() {
  const images = attachList.value.filter((a) => isImageFile(a))
  for (const item of images) {
    if (attachThumbs.value[item.id]) continue
    try {
      const res = await getAttachmentUrl(item.id)
      if (res.data) attachThumbs.value[item.id] = res.data
    } catch {
      // 取不到预览地址不影响列表展示
    }
  }
}

async function openAttach(row: BillVO) {
  attachBill.value = row
  attachList.value = []
  attachVisible.value = true
  await loadAttachments()
}

async function handleUpload(options: any) {
  const file: File = options.file
  if (!ACCEPT.includes(file.type)) {
    ElMessage.error('只支持 jpg / png / pdf / xlsx / xls 格式')
    return
  }
  if (file.size > MAX_SIZE) {
    ElMessage.error('单个票据不能超过 10MB')
    return
  }
  if (!attachBill.value) return
  uploading.value = true
  try {
    await uploadAttachment(file, 'bill', attachBill.value.id)
    ElMessage.success('票据上传成功')
    await loadAttachments()
  } catch {
    // 错误已由拦截器提示
  } finally {
    uploading.value = false
  }
}

async function handleDownload(item: AttachmentVO) {
  try {
    await downloadAttachment(item.id, item.fileName)
  } catch (e: any) {
    // 文件不存在 / 无权访问时后端返回 JSON，公共方法已弹过提示，这里只兜底
    toastError(e, '下载失败，请稍后重试')
  }
}

async function handleRemoveAttach(item: AttachmentVO) {
  try {
    await ElMessageBox.confirm(`确定删除票据「${item.fileName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteAttachment(item.id)
  ElMessage.success('已删除')
  await loadAttachments()
}

async function handleExport() {
  exporting.value = true
  try {
    syncDateRange()
    await exportBill({ ...query })
    ElMessage.success('导出完成，文件已保存到下载目录')
  } catch (e: any) {
    // 拦截器已经弹过的错误不再弹第二遍；这里是页面自己发起的判断
    toastError(e, '导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

/** 表格底部合计：只统计当前页金额，避免和分页总数混淆 */
function summaryMethod({ columns, data }: any) {
  return columns.map((col: any, index: number) => {
    if (index === 0) return '本页合计'
    if (col.label === '金额') {
      const total = (data || []).reduce((sum: number, row: any) => sum + Number(row.amount || 0), 0)
      return yuan(total)
    }
    return ''
  })
}

watch(
  () => [form.bookId, form.type],
  () => {
    form.categoryId = undefined
    loadCategories(form.bookId, form.type)
  }
)

onMounted(async () => {
  await loadBooks()
  await loadList()
})
</script>

<template>
  <div>
    <div class="card">
      <div class="page-toolbar">
        <el-select v-model="query.bookId" placeholder="账套" style="width: 160px" clearable>
          <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
        </el-select>

        <el-select v-model="query.type" placeholder="收支类型" style="width: 120px" clearable>
          <el-option label="收入" :value="1" />
          <el-option label="支出" :value="2" />
        </el-select>

        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          style="width: 260px"
        />

        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>

        <div class="spacer"></div>

        <el-button
          v-if="store.hasPermission('bill:add')"
          type="primary"
          :icon="Plus"
          @click="openDialog"
        >
          记一笔
        </el-button>
        <el-button
          v-if="store.hasPermission('bill:export')"
          :icon="Download"
          :loading="exporting"
          @click="handleExport"
        >
          导出 Excel
        </el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="list"
        border
        stripe
        show-summary
        :summary-method="summaryMethod"
        style="width: 100%"
      >
        <el-table-column prop="billNo" label="单号" width="205" class-name="cell-nowrap" />
        <el-table-column prop="billTime" label="收支时间" width="170" sortable>
          <template #default="{ row }">{{ String(row.billTime).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column prop="bookName" label="账套" width="105" />
        <el-table-column prop="categoryName" label="分类" width="95" />
        <el-table-column label="类型" width="85">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'success' : 'danger'" size="small">
              {{ row.type === 1 ? '收入' : '支出' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="amount" label="金额" width="125" align="right" sortable>
          <template #default="{ row }">
            <span :class="row.type === 1 ? 'money-income' : 'money-expense'">
              {{ row.type === 1 ? '+' : '-' }} {{ yuan(row.amount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="payType" label="支付方式" width="90" />
        <el-table-column prop="remark" label="备注" min-width="110" show-overflow-tooltip />
        <el-table-column prop="userName" label="录入人" width="100" />
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="Paperclip" @click="openAttach(row)">票据</el-button>
            <el-button
              v-if="store.hasPermission('bill:edit')"
              link
              type="primary"
              :icon="Edit"
              @click="openEdit(row)"
            >
              修改
            </el-button>
            <el-button
              v-if="store.hasPermission('bill:delete')"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              作废
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        class="pagination"
        @size-change="handleSearch"
        @current-change="loadList"
      />
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '修改账单' : '记一笔'"
      width="520px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="账套" prop="bookId">
          <el-select v-model="form.bookId" placeholder="请选择账套" style="width: 100%">
            <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="收支类型">
          <el-radio-group v-model="form.type">
            <el-radio-button :value="2">支出</el-radio-button>
            <el-radio-button :value="1">收入</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option
              v-for="c in categories"
              :key="c.id"
              :label="c.budgetAmount ? `${c.categoryName}（预算 ${yuan(c.budgetAmount)}）` : c.categoryName"
              :value="c.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="金额" prop="amount">
          <el-input-number
            v-model="form.amount"
            :min="0.01"
            :max="99999999"
            :precision="2"
            :step="10"
            controls-position="right"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="支付方式">
          <el-select v-model="form.payType" style="width: 100%">
            <el-option label="微信" value="微信" />
            <el-option label="支付宝" value="支付宝" />
            <el-option label="银行卡" value="银行卡" />
            <el-option label="现金" value="现金" />
          </el-select>
        </el-form-item>

        <el-form-item label="收支时间" prop="billTime">
          <el-date-picker
            v-model="form.billTime"
            type="datetime"
            placeholder="选择时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="attachVisible" width="820px" destroy-on-close>
      <template #header>
        <span style="font-weight: 600">票据附件</span>
        <span v-if="attachBill" class="attach-sub">
          单号 {{ attachBill.billNo }} · {{ attachBill.categoryName }} ·
          ¥ {{ yuan(attachBill.amount) }}
        </span>
      </template>

      <div class="attach-bar">
        <el-upload
          v-if="store.hasPermission('attachment:upload')"
          :show-file-list="false"
          :http-request="handleUpload"
          accept=".jpg,.jpeg,.png,.pdf,.xlsx,.xls"
        >
          <el-button type="primary" :icon="Upload" :loading="uploading">上传票据</el-button>
        </el-upload>
        <span class="hint">
          支持 jpg / png / pdf / xlsx / xls，单张不超过 10MB；图片可点缩略图看大图
        </span>
      </div>

      <el-table
        v-loading="attachLoading"
        :data="attachList"
        border
        size="small"
        empty-text="暂无票据，点上方按钮上传"
      >
        <el-table-column type="index" label="#" width="46" />
        <el-table-column label="预览" width="76" align="center">
          <template #default="{ row }">
            <el-image
              v-if="attachThumbs[row.id]"
              :src="attachThumbs[row.id]"
              :preview-src-list="[attachThumbs[row.id]]"
              :initial-index="0"
              fit="cover"
              preview-teleported
              style="width: 42px; height: 42px; border-radius: 4px"
            />
            <span v-else class="no-preview">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="fileName" label="文件名" min-width="210" show-overflow-tooltip />
        <el-table-column label="大小" width="95" align="right">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="上传时间" width="165">
          <template #default="{ row }">{{ String(row.createTime).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDownload(row)">下载</el-button>
            <el-button
              v-if="store.hasPermission('attachment:delete')"
              link
              type="danger"
              @click="handleRemoveAttach(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<style scoped>
.spacer {
  flex: 1;
}

.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}

.attach-bar {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 12px;
}

.attach-sub {
  margin-left: 12px;
  font-size: 13px;
  font-weight: 400;
  color: #8a95a1;
}

.hint {
  font-size: 12px;
  line-height: 1.4;
  color: #8a95a1;
}

.no-preview {
  color: #b6bec8;
  font-size: 12px;
}

/* 单号是一串定长编码，折行会把尾部数字挤到下一行，不好核对 */
:deep(.cell-nowrap .cell) {
  white-space: nowrap;
}
</style>
