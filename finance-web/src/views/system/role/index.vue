<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance } from 'element-plus'
import { Plus, Refresh, Setting } from '@element-plus/icons-vue'
import {
  assignPermissions,
  createRole,
  listRoles,
  permissionTree,
  rolePermissions,
  updateRole
} from '@/api/system'
import { useUserStore } from '@/stores/user'
import type { PermissionNode, RoleSaveForm, RoleVO } from '@/api/types'

const store = useUserStore()

const roles = ref<RoleVO[]>([])
const loading = ref(false)

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<RoleSaveForm>({ roleName: '', roleKey: '', dataScope: 1 })

const rules = {
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  roleKey: [{ required: true, message: '请输入角色标识，如 finance', trigger: 'blur' }]
}

/* ---------------- 分配权限 ---------------- */
const permVisible = ref(false)
const permLoading = ref(false)
const permSaving = ref(false)
const permTree = ref<PermissionNode[]>([])
const currentRole = ref<RoleVO | null>(null)
const treeRef = ref<any>()
const treeProps = { label: 'permName', children: 'children' }

/**
 * 数据范围只有两档：仅本人 / 全部账套。
 * 原来的「本部门数据」在本系统里没有部门概念，选了和「全部」效果一样，
 * 属于向用户承诺了系统做不到的能力，已删除；历史数据里的 2 统一按「全部」展示。
 */
function dataScopeName(scope: number) {
  return scope === 1 ? '仅本人数据' : '全部数据'
}

function dataScopeTagType(scope: number) {
  return scope === 1 ? 'info' : 'danger'
}

async function loadRoles() {
  loading.value = true
  try {
    const res = await listRoles()
    roles.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { roleName: '', roleKey: '', dataScope: 1 })
  dialogVisible.value = true
}

function openEdit(row: RoleVO) {
  editingId.value = row.id
  Object.assign(form, {
    roleName: row.roleName,
    roleKey: row.roleKey,
    dataScope: row.dataScope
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
      await updateRole(editingId.value, { ...form })
      ElMessage.success('角色已更新')
    } else {
      await createRole({ ...form })
      ElMessage.success('角色已创建，请继续分配权限')
    }
    dialogVisible.value = false
    await loadRoles()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    saving.value = false
  }
}

function collectLeafIds(nodes: PermissionNode[]): number[] {
  const ids: number[] = []
  for (const node of nodes) {
    if (node.children && node.children.length) {
      ids.push(...collectLeafIds(node.children))
    } else {
      ids.push(node.id)
    }
  }
  return ids
}

async function openAssign(row: RoleVO) {
  currentRole.value = row
  permVisible.value = true
  permLoading.value = true
  try {
    const [treeRes, assignedRes] = await Promise.all([permissionTree(), rolePermissions(row.id)])
    permTree.value = treeRes.data || []
    const assigned = assignedRes.data || []
    const leafIds = collectLeafIds(permTree.value)
    // 只回显叶子节点，父节点由树组件联动勾选，避免父节点勾选后连带全选子节点
    const checkedLeafIds = assigned.filter((id) => leafIds.includes(id))
    await new Promise((resolve) => setTimeout(resolve, 0))
    treeRef.value?.setCheckedKeys(checkedLeafIds)
  } finally {
    permLoading.value = false
  }
}

async function submitAssign() {
  if (!currentRole.value) return
  const checked: number[] = treeRef.value?.getCheckedKeys() || []
  const halfChecked: number[] = treeRef.value?.getHalfCheckedKeys() || []
  // 必须合并半选父节点，否则父菜单未保存，子菜单不会渲染
  const allIds = Array.from(new Set([...checked, ...halfChecked]))

  if (!allIds.length) {
    ElMessage.warning('请至少选择一项权限')
    return
  }

  permSaving.value = true
  try {
    await assignPermissions(currentRole.value.id, allIds)
    ElMessage.success('权限已更新，相关用户重新登录后生效')
    permVisible.value = false
    await loadRoles()
  } catch {
    // 业务错误由拦截器提示
  } finally {
    permSaving.value = false
  }
}

onMounted(loadRoles)
</script>

<template>
  <div class="card">
    <div class="page-toolbar">
      <span class="card-title-inline">角色与权限</span>
      <div class="spacer"></div>
      <el-button :icon="Refresh" @click="loadRoles">刷新</el-button>
      <el-button v-if="store.hasPermission('role:add')" type="primary" :icon="Plus" @click="openCreate">
        新增角色
      </el-button>
    </div>

    <el-table v-loading="loading" :data="roles" border stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="50" />
      <el-table-column prop="roleName" label="角色名称" min-width="110" show-overflow-tooltip />
      <el-table-column prop="roleKey" label="角色标识" width="105" show-overflow-tooltip />
      <el-table-column label="数据范围" width="105">
        <template #default="{ row }">
          <el-tag :type="dataScopeTagType(row.dataScope)" size="small">
            {{ dataScopeName(row.dataScope) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="permCount" label="权限项" width="72" align="center" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="store.hasPermission('role:assign')"
            link
            type="primary"
            :icon="Setting"
            @click="openAssign(row)"
          >
            分配权限
          </el-button>
          <el-button
            v-if="store.hasPermission('role:edit')"
            link
            type="primary"
            @click="openEdit(row)"
          >
            编辑
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-alert
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="数据范围决定该角色能看谁的数据：仅本人 → 只能看自己提交的账单；全部数据 → 可查看所有用户数据。"
    />

    <!-- 新增 / 编辑角色 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑角色' : '新增角色'"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="如 财务人员" />
        </el-form-item>
        <el-form-item label="角色标识" prop="roleKey">
          <el-input v-model="form.roleKey" :disabled="!!editingId" placeholder="如 finance" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option label="仅本人数据" :value="1" />
            <el-option label="全部数据" :value="3" />
          </el-select>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配权限 -->
    <el-dialog
      v-model="permVisible"
      :title="`分配权限 - ${currentRole?.roleName || ''}`"
      width="560px"
      :close-on-click-modal="false"
    >
      <div v-loading="permLoading" class="perm-box">
        <el-tree
          ref="treeRef"
          :data="permTree"
          :props="treeProps"
          node-key="id"
          show-checkbox
          default-expand-all
          :check-on-click-node="false"
        >
          <template #default="{ data }">
            <span class="tree-node">
              <span>{{ data.permName }}</span>
              <el-tag v-if="data.type === 1" type="success" size="small" effect="plain">菜单</el-tag>
              <el-tag v-else type="info" size="small" effect="plain">按钮</el-tag>
              <span v-if="data.permKey" class="perm-key">{{ data.permKey }}</span>
            </span>
          </template>
        </el-tree>
      </div>

      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" :loading="permSaving" @click="submitAssign">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.spacer {
  flex: 1;
}

.card-title-inline {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.tip {
  margin-top: 16px;
}

.perm-box {
  max-height: 460px;
  overflow: auto;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 8px;
}

.tree-node {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.perm-key {
  color: #909399;
  font-size: 12px;
}
</style>
