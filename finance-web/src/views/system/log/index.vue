<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Refresh, View } from '@element-plus/icons-vue'
import { pageLogs } from '@/api/system'
import type { OperateLogVO } from '@/api/types'

const list = ref<OperateLogVO[]>([])
const loading = ref(false)
const total = ref(0)

const query = reactive({
  username: '',
  businessType: '',
  startTime: '',
  endTime: '',
  pageNum: 1,
  pageSize: 10
})

const businessOptions = ['登录', '账单', '报销', '分类', '账套', '用户', '角色', '系统']

const detailVisible = ref(false)
const currentRow = ref<OperateLogVO | null>(null)

async function loadList() {
  loading.value = true
  try {
    const res = await pageLogs({
      username: query.username || undefined,
      businessType: query.businessType || undefined,
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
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
  Object.assign(query, {
    username: '',
    businessType: '',
    startTime: '',
    endTime: '',
    pageNum: 1
  })
  loadList()
}

function prettyJson(text?: string) {
  if (!text) return '—'
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

function openDetail(row: OperateLogVO) {
  currentRow.value = row
  detailVisible.value = true
}

onMounted(loadList)
</script>

<template>
  <div class="card">
    <div class="page-toolbar wrap">
      <el-input
        v-model="query.username"
        placeholder="操作人账号"
        clearable
        style="width: 160px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />

      <el-select v-model="query.businessType" placeholder="业务模块" clearable style="width: 130px">
        <el-option v-for="b in businessOptions" :key="b" :label="b" :value="b" />
      </el-select>

      <el-date-picker
        v-model="query.startTime"
        type="datetime"
        placeholder="开始时间"
        value-format="YYYY-MM-DD[T]HH:mm:ss"
        style="width: 190px"
      />
      <el-date-picker
        v-model="query.endTime"
        type="datetime"
        placeholder="结束时间"
        value-format="YYYY-MM-DD[T]HH:mm:ss"
        style="width: 190px"
      />

      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="操作人" width="110" />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column prop="businessType" label="模块" width="90" />
      <el-table-column prop="operateType" label="操作" width="100" />
      <el-table-column label="时间" width="190" class-name="cell-nowrap">
        <template #default="{ row }">{{ String(row.operateTime || '').replace('T', ' ') }}</template>
      </el-table-column>
      <el-table-column label="变更快照" min-width="120" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.beforeData || row.afterData" size="small" type="success">可追溯</el-tag>
          <span v-else class="no-snap">—</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" align="center">
        <template #default="{ row }">
          <el-button link type="primary" :icon="View" @click="openDetail(row)">详情</el-button>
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

    <el-dialog v-model="detailVisible" title="操作详情" width="720px" :close-on-click-modal="false">
      <el-descriptions v-if="currentRow" :column="2" border size="small">
        <el-descriptions-item label="操作人">{{ currentRow.username }}</el-descriptions-item>
        <el-descriptions-item label="IP">{{ currentRow.ip }}</el-descriptions-item>
        <el-descriptions-item label="模块">{{ currentRow.businessType }}</el-descriptions-item>
        <el-descriptions-item label="操作">{{ currentRow.operateType }}</el-descriptions-item>
        <el-descriptions-item label="时间" :span="2">{{ currentRow.operateTime }}</el-descriptions-item>
      </el-descriptions>

      <!-- 链路 ID 与原始 JSON 属于研发排障信息，默认折叠，避免日志页暴露技术细节 -->
      <el-collapse class="tech-collapse">
        <el-collapse-item title="技术详情（研发排障用）" name="tech">
          <div class="tech-row">链路 ID：{{ currentRow?.traceId || '—' }}</div>
          <div class="json-block">
            <div class="json-title">修改前</div>
            <pre class="json-body">{{ prettyJson(currentRow?.beforeData) }}</pre>
            <div class="json-title">修改后</div>
            <pre class="json-body">{{ prettyJson(currentRow?.afterData) }}</pre>
          </div>
        </el-collapse-item>
      </el-collapse>

      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-toolbar.wrap {
  flex-wrap: wrap;
  gap: 10px;
}

.page-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.json-block {
  margin-top: 10px;
}

.tech-collapse {
  margin-top: 16px;
  border-top: 1px solid #ebeef5;
}

.tech-row {
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}

.json-title {
  font-size: 13px;
  font-weight: 600;
  color: #606266;
  margin: 10px 0 6px;
}

.json-body {
  margin: 0;
  max-height: 200px;
  overflow: auto;
  background: #f6f8fa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px 12px;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

/* 时间是定长文本，折行会把秒数挤到下一行 */
:deep(.cell-nowrap .cell) {
  white-space: nowrap;
}

.no-snap {
  color: #b6bec8;
  font-size: 12px;
}
</style>
