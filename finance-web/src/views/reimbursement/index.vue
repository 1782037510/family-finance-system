<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, Refresh, CircleCheck, CircleClose } from '@element-plus/icons-vue'
import { listBooks, listCategories } from '@/api/book'
import {
  auditReimbursement,
  cancelReimbursement,
  createReimbursement,
  pageReimbursement
} from '@/api/reimbursement'
import { useUserStore } from '@/stores/user'
import { formatMoney } from '@/utils/format'
import type {
  AccountBook,
  Category,
  ReimbursementForm,
  ReimbursementQuery,
  ReimbursementVO
} from '@/api/types'

const store = useUserStore()

const books = ref<AccountBook[]>([])
const categories = ref<Category[]>([])
const list = ref<ReimbursementVO[]>([])
const loading = ref(false)
const total = ref(0)

const query = reactive<ReimbursementQuery>({
  bookId: undefined,
  status: undefined,
  pageNum: 1,
  pageSize: 10
})

const createVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<ReimbursementForm>({
  bookId: undefined,
  categoryId: undefined,
  amount: undefined,
  reason: ''
})

const auditVisible = ref(false)
const auditing = ref(false)
const currentRow = ref<ReimbursementVO | null>(null)
const auditForm = reactive({ pass: true, rejectMsg: '' })

const formRules = {
  bookId: [{ required: true, message: '请选择账套', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择支出分类', trigger: 'change' }],
  amount: [{ required: true, message: '请输入金额', trigger: 'blur' }],
  reason: [{ required: true, message: '请填写报销事由', trigger: 'blur' }]
}

async function loadBooks() {
  const res = await listBooks()
  books.value = res.data || []
}

async function loadCategories(bookId?: number) {
  if (!bookId) {
    categories.value = []
    return
  }
  const res = await listCategories(bookId, 2)
  categories.value = res.data || []
}

async function loadList() {
  loading.value = true
  try {
    const res = await pageReimbursement({
      bookId: query.bookId,
      status: query.status,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function resetQuery() {
  query.bookId = undefined
  query.status = undefined
  query.pageNum = 1
  loadList()
}

async function openCreate() {
  Object.assign(form, {
    bookId: books.value[0]?.id,
    categoryId: undefined,
    amount: undefined,
    reason: ''
  })
  await loadCategories(form.bookId)
  createVisible.value = true
}

async function onFormBookChange(bookId: number) {
  form.categoryId = undefined
  await loadCategories(bookId)
}

async function submitCreate() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    await createReimbursement({ ...form })
    ElMessage.success('报销申请已提交')
    createVisible.value = false
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

function openAudit(row: ReimbursementVO) {
  currentRow.value = row
  Object.assign(auditForm, { pass: true, rejectMsg: '' })
  auditVisible.value = true
}

async function submitAudit() {
  if (!currentRow.value) return
  if (!auditForm.pass && !auditForm.rejectMsg.trim()) {
    ElMessage.warning('驳回时必须填写驳回意见')
    return
  }
  auditing.value = true
  try {
    await auditReimbursement(
      currentRow.value.id,
      auditForm.pass,
      auditForm.pass ? undefined : auditForm.rejectMsg.trim()
    )
    ElMessage.success(auditForm.pass ? '审核通过，已生成一笔支出账单' : '已驳回')
    auditVisible.value = false
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    auditing.value = false
  }
}

async function handleCancel(row: ReimbursementVO) {
  try {
    await ElMessageBox.confirm(`确定撤销报销单「${row.reimbNo}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await cancelReimbursement(row.id)
    ElMessage.success('已撤销')
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  }
}

function statusTagType(status: number) {
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  if (status === 3) return 'info'
  return 'warning'
}

onMounted(async () => {
  await loadBooks()
  await loadList()
})
</script>

<template>
  <div>
    <div class="card">
      <div class="page-toolbar">
        <el-select
          v-model="query.bookId"
          placeholder="全部账套"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
        </el-select>

        <el-select
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 130px"
          @change="handleSearch"
        >
          <el-option label="待审核" :value="0" />
          <el-option label="已通过" :value="1" />
          <el-option label="已驳回" :value="2" />
          <el-option label="已撤销" :value="3" />
        </el-select>

        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>

        <div class="spacer"></div>

        <el-button
          v-if="store.hasPermission('reimbursement:add')"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          提交报销
        </el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
        <el-table-column prop="reimbNo" label="单据号" width="205" class-name="cell-nowrap" />
        <el-table-column prop="bookName" label="账套" width="105" />
        <el-table-column prop="categoryName" label="分类" width="90" />
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">
            <span class="money-expense">¥ {{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="事由" min-width="170" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交人 / 时间" width="162">
          <template #default="{ row }">
            <div>{{ row.userName }}</div>
            <div class="sub-time">{{ String(row.createTime || '').replace('T', ' ') }}</div>
          </template>
        </el-table-column>
        <el-table-column label="审核" min-width="170">
          <template #default="{ row }">
            <div v-if="row.status === 0" class="text-muted">待审核</div>
            <div v-else-if="row.status === 3" class="text-muted">申请人已撤销</div>
            <div v-else>
              <div>{{ row.auditUserName || '—' }} · {{ row.auditTime || '' }}</div>
              <div v-if="row.status === 2" class="reject-msg">驳回：{{ row.rejectMsg }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 0">
              <!-- 自己的单子不显示审核按钮，避免出现"自己批自己"的入口 -->
              <el-button
                v-if="store.hasPermission('reimbursement:audit') && row.userId !== store.userInfo?.userId"
                link
                type="primary"
                :icon="CircleCheck"
                @click="openAudit(row)"
              >
                审核
              </el-button>
              <span
                v-else-if="row.userId === store.userInfo?.userId"
                class="text-muted"
              >待他人审核</span>
              <el-button
                v-if="store.hasPermission('reimbursement:cancel') && row.userId === store.userInfo?.userId"
                link
                type="danger"
                @click="handleCancel(row)"
              >
                撤销
              </el-button>
            </template>
            <span v-else-if="row.status === 3" class="text-muted">已撤销</span>
            <span v-else class="text-muted">已办结</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="page-pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadList"
          @size-change="handleSearch"
        />
      </div>
    </div>

    <!-- 提交报销 -->
    <el-dialog v-model="createVisible" title="提交报销" width="500px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="账套" prop="bookId">
          <el-select v-model="form.bookId" placeholder="请选择账套" style="width: 100%" @change="onFormBookChange">
            <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="支出分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择支出分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="报销金额" prop="amount">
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

        <el-form-item label="报销事由" prop="reason">
          <el-input
            v-model="form.reason"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="如：9 月房租报销"
          />
        </el-form-item>

        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="审核通过后会自动生成一笔支出账单，并占用该分类当月预算额度。"
        />
      </el-form>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="auditVisible" title="审核报销单" width="480px" :close-on-click-modal="false">
      <el-descriptions v-if="currentRow" :column="2" border size="small">
        <el-descriptions-item label="单据号">{{ currentRow.reimbNo }}</el-descriptions-item>
        <el-descriptions-item label="金额">
          <span class="money-expense">¥ {{ formatMoney(currentRow.amount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="账套">{{ currentRow.bookName }}</el-descriptions-item>
        <el-descriptions-item label="分类">{{ currentRow.categoryName }}</el-descriptions-item>
        <el-descriptions-item label="提交人">{{ currentRow.userName }}</el-descriptions-item>
        <el-descriptions-item label="事由">{{ currentRow.reason }}</el-descriptions-item>
      </el-descriptions>

      <el-form label-width="90px" class="audit-form">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.pass">
            <el-radio-button :value="true">通过</el-radio-button>
            <el-radio-button :value="false">驳回</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="!auditForm.pass" label="驳回意见" required>
          <el-input
            v-model="auditForm.rejectMsg"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="请说明驳回原因，便于提交人修改后重新提交"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button
          :type="auditForm.pass ? 'primary' : 'danger'"
          :loading="auditing"
          :icon="auditForm.pass ? CircleCheck : CircleClose"
          @click="submitAudit"
        >
          确认{{ auditForm.pass ? '通过' : '驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.spacer {
  flex: 1;
}

.text-muted {
  color: #909399;
  font-size: 13px;
}

.reject-msg {
  color: #f56c6c;
  font-size: 12px;
}

.sub-time {
  color: #909399;
  font-size: 12px;
  white-space: nowrap;
}

/* 单据号是定长编码，折行会把尾部数字挤到下一行 */
:deep(.cell-nowrap .cell) {
  white-space: nowrap;
}

.page-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.audit-form {
  margin-top: 16px;
}
</style>
