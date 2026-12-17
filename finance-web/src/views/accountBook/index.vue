<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, Refresh, Edit, Delete } from '@element-plus/icons-vue'
import { createBook, deleteBook, listAllBooks, updateBook } from '@/api/book'
import { useUserStore } from '@/stores/user'
import type { AccountBook, AccountBookSaveForm } from '@/api/types'

const store = useUserStore()

const list = ref<AccountBook[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)

const formRef = ref<FormInstance>()
const form = reactive<AccountBookSaveForm>({
  bookName: '',
  remark: '',
  status: 1
})

const formRules = {
  bookName: [{ required: true, message: '请输入账套名称', trigger: 'blur' }]
}

async function loadList() {
  loading.value = true
  try {
    const res = await listAllBooks()
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { bookName: '', remark: '', status: 1 })
  dialogVisible.value = true
}

function openEdit(row: AccountBook) {
  editingId.value = row.id
  Object.assign(form, {
    bookName: row.bookName,
    remark: row.remark || '',
    status: row.status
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
      await updateBook(editingId.value, { ...form })
      ElMessage.success('账套已更新')
    } else {
      await createBook({ ...form })
      ElMessage.success('账套新增成功')
    }
    dialogVisible.value = false
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: AccountBook) {
  try {
    await ElMessageBox.confirm(
      `确定删除账套「${row.bookName}」吗？账套下存在账单或分类时会被拒绝。`,
      '提示',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deleteBook(row.id)
    ElMessage.success('已删除')
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  }
}

onMounted(loadList)
</script>

<template>
  <div>
    <div class="card">
      <div class="page-toolbar">
        <span class="page-title">账套列表</span>
        <el-button :icon="Refresh" @click="loadList">刷新</el-button>

        <div class="spacer"></div>

        <el-button
          v-if="store.hasPermission('book:add')"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增账套
        </el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column prop="bookName" label="账套名称" min-width="130" show-overflow-tooltip />
        <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="store.hasPermission('book:edit')" label="操作" width="135" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="Edit" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" :icon="Delete" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="page-tip">
        停用后的账套不会出现在记账下拉里，已有账单不受影响；账套下有账单或分类时不能删除，建议改为停用。
      </div>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑账套' : '新增账套'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="账套名称" prop="bookName">
          <el-input v-model="form.bookName" maxlength="50" placeholder="如：家庭账本 / 工作室台账" />
        </el-form-item>

        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>

        <el-form-item label="启用状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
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

.page-title {
  font-weight: 600;
  color: #303133;
}

.page-tip {
  margin-top: 12px;
  color: #909399;
  font-size: 13px;
}
</style>
