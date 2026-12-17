<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, Refresh, Search, ArrowDown } from '@element-plus/icons-vue'
import {
  createUser,
  deleteUser,
  pageUsers,
  resetPassword,
  updateUser,
  listRoles
} from '@/api/system'
import { useUserStore } from '@/stores/user'
import type { RoleVO, UserAdmin, UserSaveForm } from '@/api/types'

const store = useUserStore()

const list = ref<UserAdmin[]>([])
const roles = ref<RoleVO[]>([])
const loading = ref(false)
const total = ref(0)

const query = reactive({ keyword: '', pageNum: 1, pageSize: 10 })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<UserSaveForm>({
  username: '',
  nickname: '',
  roleId: undefined,
  status: 1,
  password: ''
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '长度 3-20 个字符', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [{ required: true, message: '请输入初始密码', trigger: 'blur' }]
}

async function loadList() {
  loading.value = true
  try {
    const res = await pageUsers({
      keyword: query.keyword || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

async function loadRoles() {
  const res = await listRoles()
  roles.value = res.data || []
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function formatTime(v?: string) {
  return v ? v.replace('T', ' ').slice(0, 16) : '—'
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { username: '', nickname: '', roleId: undefined, status: 1, password: '' })
  dialogVisible.value = true
}

function openEdit(row: UserAdmin) {
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    nickname: row.nickname,
    roleId: row.roleId,
    status: row.status,
    password: ''
  })
  dialogVisible.value = true
}

async function submitForm() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    if (editingId.value) {
      await updateUser(editingId.value, { ...form, password: undefined })
      ElMessage.success('用户已更新')
    } else {
      await createUser({ ...form })
      ElMessage.success('用户已创建')
    }
    dialogVisible.value = false
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

async function handleReset(row: UserAdmin) {
  try {
    await ElMessageBox.confirm(
      `确定重置用户「${row.username}」的密码为 123456 吗？该用户当前登录状态会立即失效。`,
      '重置密码',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await resetPassword(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch {
    // 业务错误由拦截器提示
  }
}

async function handleDelete(row: UserAdmin) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.username}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteUser(row.id)
    ElMessage.success('已删除')
    await loadList()
  } catch {
    // 业务错误由拦截器提示
  }
}

onMounted(async () => {
  await loadRoles()
  await loadList()
})
</script>

<template>
  <div class="card">
    <div class="page-toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="用户名 / 昵称"
        clearable
        style="width: 200px"
        :prefix-icon="Search"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="loadList">刷新</el-button>
      <div class="spacer"></div>
      <el-button v-if="store.hasPermission('user:add')" type="primary" :icon="Plus" @click="openCreate">
        新增用户
      </el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="50" />
      <el-table-column prop="username" label="用户名" width="150" show-overflow-tooltip />
      <el-table-column prop="nickname" label="昵称" min-width="95" show-overflow-tooltip />
      <el-table-column prop="roleName" label="角色" width="100" show-overflow-tooltip />
      <el-table-column label="状态" width="85">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
          <div v-if="row.loginFailCount > 0" class="fail-count">失败 {{ row.loginFailCount }} 次</div>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="168" class-name="cell-nowrap">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="165" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="store.hasPermission('user:edit')"
            link
            type="primary"
            @click="openEdit(row)"
          >
            编辑
          </el-button>
          <!-- 危险/低频操作收进「更多」下拉，避免三个按钮挤成两行 -->
          <el-dropdown
            v-if="store.hasPermission('user:reset') || store.hasPermission('user:delete')"
            trigger="click"
            style="margin-left: 8px"
          >
            <el-button link type="primary">
              更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item
                  v-if="store.hasPermission('user:reset')"
                  @click="handleReset(row)"
                >
                  重置密码
                </el-dropdown-item>
                <el-dropdown-item
                  v-if="store.hasPermission('user:delete')"
                  divided
                  class="danger-item"
                  @click="handleDelete(row)"
                >
                  删除用户
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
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

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑用户' : '新增用户'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!editingId" placeholder="登录账号，3-20 个字符" />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="展示名称" />
        </el-form-item>
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="form.roleId" placeholder="请选择角色" style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="建议 6 位以上" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.spacer {
  flex: 1;
}

.fail-count {
  color: #f56c6c;
  font-size: 12px;
  line-height: 1.4;
}

.page-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

/* 创建时间是定长文本，折行会让表格显得拥挤 */
:deep(.cell-nowrap .cell) {
  white-space: nowrap;
}

/* 下拉里的删除项用红色，保持危险操作的可识别性 */
:deep(.danger-item) {
  color: #f56c6c;
}
</style>
