<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, Refresh, Edit, Delete } from '@element-plus/icons-vue'
import { listBooks } from '@/api/book'
import { budgetUsage, createCategory, deleteCategory, updateCategory } from '@/api/category'
import { useUserStore } from '@/stores/user'
import { formatMoney, localMonth } from '@/utils/format'
import type { AccountBook, CategoryBudget, CategorySaveForm } from '@/api/types'

const store = useUserStore()

const books = ref<AccountBook[]>([])
const list = ref<CategoryBudget[]>([])
const bookId = ref<number>()
const month = ref(localMonth())
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)

const formRef = ref<FormInstance>()
const form = reactive<CategorySaveForm>({
  bookId: undefined,
  categoryName: '',
  type: 2,
  budgetAmount: 0
})

const formRules = {
  categoryName: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择收支类型', trigger: 'change' }]
}


async function loadBooks() {
  const res = await listBooks()
  books.value = res.data || []
  if (!bookId.value && books.value.length) {
    bookId.value = books.value[0].id
  }
}

async function loadList() {
  if (!bookId.value) return
  loading.value = true
  try {
    const res = await budgetUsage(bookId.value, month.value)
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    bookId: bookId.value,
    categoryName: '',
    type: 2,
    budgetAmount: 0
  })
  dialogVisible.value = true
}

function openEdit(row: CategoryBudget) {
  editingId.value = row.categoryId
  Object.assign(form, {
    bookId: bookId.value,
    categoryName: row.categoryName,
    type: row.type,
    budgetAmount: row.budgetAmount
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    if (editingId.value) {
      await updateCategory(editingId.value, { ...form })
      ElMessage.success('分类已更新')
    } else {
      await createCategory({ ...form })
      ElMessage.success('分类新增成功')
    }
    dialogVisible.value = false
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: CategoryBudget) {
  try {
    await ElMessageBox.confirm(`确定删除分类「${row.categoryName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await deleteCategory(row.categoryId)
  ElMessage.success('已删除')
  await loadList()
}

function progressStatus(row: CategoryBudget) {
  if (row.exceeded) return 'exception'
  if (row.usagePercent !== null && row.usagePercent >= 80) return 'warning'
  return 'success'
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
        <el-select v-model="bookId" placeholder="账套" style="width: 160px" @change="loadList">
          <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
        </el-select>

        <el-date-picker
          v-model="month"
          type="month"
          placeholder="月份"
          value-format="YYYY-MM"
          style="width: 150px"
          @change="loadList"
        />

        <el-button :icon="Refresh" @click="loadList">刷新</el-button>

        <div class="spacer"></div>

        <el-button
          v-if="store.hasPermission('category:add')"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增分类
        </el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
        <el-table-column prop="categoryName" label="分类名称" min-width="130" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'success' : 'danger'" size="small">
              {{ row.type === 1 ? '收入' : '支出' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="月度预算" width="120" align="right">
          <template #default="{ row }">
            {{ row.budgetAmount > 0 ? '¥ ' + formatMoney(row.budgetAmount) : '不限制' }}
          </template>
        </el-table-column>
        <el-table-column label="本月已用" width="120" align="right">
          <template #default="{ row }">¥ {{ formatMoney(row.usedAmount) }}</template>
        </el-table-column>
        <el-table-column label="剩余" width="120" align="right">
          <template #default="{ row }">
            <span v-if="row.remainAmount === null || row.remainAmount === undefined" class="text-muted">—</span>
            <span v-else :class="row.exceeded ? 'money-expense' : ''">
              ¥ {{ formatMoney(row.remainAmount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="使用率" min-width="160">
          <template #default="{ row }">
            <div v-if="row.usagePercent === null || row.usagePercent === undefined" class="text-muted">
              未设置预算
            </div>
            <el-progress
              v-else
              :percentage="Math.min(Number(row.usagePercent), 100)"
              :status="progressStatus(row)"
              :stroke-width="12"
            >
              <span :class="row.exceeded ? 'money-expense' : ''">
                {{ row.usagePercent }}%
              </span>
            </el-progress>
          </template>
        </el-table-column>
        <el-table-column v-if="store.hasPermission('category:edit')" label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" :icon="Delete" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑分类' : '新增分类'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="账套" prop="bookId">
          <el-select v-model="form.bookId" placeholder="请选择账套" style="width: 100%" disabled>
            <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="form.categoryName" maxlength="30" placeholder="如：餐饮 / 交通" />
        </el-form-item>

        <el-form-item label="收支类型" prop="type">
          <el-radio-group v-model="form.type" :disabled="editingId !== null">
            <el-radio-button :value="2">支出</el-radio-button>
            <el-radio-button :value="1">收入</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="月度预算">
          <el-input-number
            v-model="form.budgetAmount"
            :min="0"
            :max="99999999"
            :precision="2"
            :step="100"
            controls-position="right"
            style="width: 100%"
          />
          <div class="form-tip">填 0 表示不限制额度（不做超预算拦截）</div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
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
}

.form-tip {
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
}
</style>
