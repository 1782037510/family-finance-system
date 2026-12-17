<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { listBooks } from '@/api/book'
import { summaryBill } from '@/api/bill'
import { formatMoney, localMonth, yuan } from '@/utils/format'
import type { AccountBook, BillSummary } from '@/api/types'

const books = ref<AccountBook[]>([])
const bookId = ref<number>()
// 必须用本地时区取月份：toISOString 是 UTC，每月 1 号 0-8 点会显示成上个月
const month = ref(localMonth())
const loading = ref(false)
/** 请求序号：快速切账套时只认最后一次请求，避免旧响应覆盖新数据 */
let summarySeq = 0

const summary = ref<BillSummary>({ income: 0, expense: 0, balance: 0, categoryStats: [] })
const chartRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

async function loadBooks() {
  const res = await listBooks()
  books.value = res.data || []
  if (books.value.length && !bookId.value) {
    bookId.value = books.value[0].id
  }
}

async function loadSummary() {
  if (!bookId.value) return
  const seq = ++summarySeq
  loading.value = true
  try {
    const res = await summaryBill({ bookId: bookId.value, month: month.value })
    if (seq !== summarySeq) return // 已有更新的请求发出，丢弃这次结果
    summary.value = res.data
    renderChart()
  } catch {
    // 请求失败由拦截器统一提示，这里只负责不再渲染脏数据
  } finally {
    if (seq === summarySeq) loading.value = false
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  const data = summary.value.categoryStats || []
  chart.setOption(
    {
      tooltip: { trigger: 'item', formatter: '{b}<br/>{c} 元（{d}%）' },
      legend: { bottom: 0, type: 'scroll' },
      series: [
        {
          name: '支出分类',
          type: 'pie',
          radius: ['42%', '66%'],
          center: ['50%', '46%'],
          avoidLabelOverlap: true,
          itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
          label: { show: true, formatter: (p: any) => `${p.name}\n${formatMoney(p.value)} 元` },
          data: data.map((item) => ({ name: item.name, value: item.amount }))
        }
      ]
    },
    true
  )
  chart.resize()
}

function handleResize() {
  chart?.resize()
}

onMounted(async () => {
  // loadBooks 里给 bookId 赋值会触发一次 watch，这里不再重复调用，避免首屏打两次汇总
  await loadBooks()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})

watch([bookId, month], () => loadSummary(), { immediate: true })
</script>

<template>
  <div v-loading="loading">
    <div class="page-toolbar">
      <el-select v-model="bookId" placeholder="选择账套" style="width: 180px">
        <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
      </el-select>

      <el-date-picker
        v-model="month"
        type="month"
        placeholder="选择月份"
        value-format="YYYY-MM"
        style="width: 160px"
      />

      <el-button :icon="Refresh" @click="loadSummary">刷新</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :span="8">
        <div class="card stat-card">
          <div class="stat-label">本月收入</div>
          <div class="stat-value money-income">{{ yuan(summary.income) }}</div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="card stat-card">
          <div class="stat-label">本月支出</div>
          <div class="stat-value money-expense">{{ yuan(summary.expense) }}</div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="card stat-card">
          <div class="stat-label">本月结余</div>
          <div class="stat-value" :class="summary.balance >= 0 ? 'money-income' : 'money-expense'">
            {{ yuan(summary.balance) }}
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="card chart-card">
      <div ref="chartRef" class="chart"></div>
      <el-empty v-if="!summary.categoryStats.length" description="本月还没有支出记录，记一笔试试" />
    </div>
  </div>
</template>

<style scoped>
/* 与报表页保持同一套统计卡样式：浅灰底 + 左侧色条 */
.stat-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  background: #f6f8fa;
  border-left: 4px solid #409eff;
}

.stat-card:nth-child(1),
.el-col:nth-child(1) .stat-card {
  border-left-color: #67c23a;
}

.el-col:nth-child(2) .stat-card {
  border-left-color: #f56c6c;
}

.el-col:nth-child(3) .stat-card {
  border-left-color: #409eff;
}

.stat-label {
  font-size: 13px;
  color: #909399;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
}

.chart-card {
  margin-top: 16px;
  position: relative;
}

.chart {
  width: 100%;
  height: 340px;
}

.chart-card .el-empty {
  position: absolute;
  inset: 0;
  background: rgba(255, 255, 255, 0.9);
}
</style>
