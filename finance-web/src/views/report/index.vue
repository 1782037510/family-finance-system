<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { listBooks } from '@/api/book'
import { monthlyTrend, reportSummary } from '@/api/report'
import { formatMoney, localMonth } from '@/utils/format'
import { toastError } from '@/api/request'
import type { AccountBook, BillSummary, TrendPoint } from '@/api/types'

const books = ref<AccountBook[]>([])
const bookId = ref<number>()
const months = ref(6)
const loading = ref(false)

const trend = ref<TrendPoint[]>([])
const summary = ref<BillSummary>({ income: 0, expense: 0, balance: 0, categoryStats: [] })

const chartRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

// 统计月份跟着页面刷新走：跨月后回到页面不能还显示上个月
const currentMonth = ref(localMonth())
// 请求序号：连续切换账套 / 月份时，旧请求的结果不能覆盖新请求
let loadSeq = 0

/** 趋势是否全为 0：只有一个月有数据时折线会像断崖，必须给空态提示 */
const hasTrendData = computed(() =>
  trend.value.some((i) => Number(i.income) !== 0 || Number(i.expense) !== 0)
)

/** 分类排行合计行：金额求和、占比 100% */
function rankingSummary({ columns, data }: any) {
  return columns.map((col: any, index: number) => {
    if (index === 0) return '合计'
    if (col.label === '金额') {
      const total = (data || []).reduce((s: number, r: any) => s + Number(r.amount || 0), 0)
      return `¥ ${formatMoney(total)}`
    }
    if (col.label === '占比') {
      const total = (data || []).reduce((s: number, r: any) => s + Number(r.percent || 0), 0)
      return `${total.toFixed(1)}%`
    }
    return ''
  })
}

const expenseRanking = computed(() => {
  const list = [...(summary.value.categoryStats || [])].sort((a, b) => b.amount - a.amount)
  const max = list.length ? Math.max(...list.map((i) => i.amount), 1) : 1
  const totalExpense = list.reduce((s, i) => s + i.amount, 0)
  return list.map((item) => ({
    name: item.name,
    amount: item.amount,
    percent: totalExpense ? (item.amount / totalExpense) * 100 : 0,
    barPercent: (item.amount / max) * 100
  }))
})

async function loadBooks() {
  const res = await listBooks()
  books.value = res.data || []
  if (books.value.length && !bookId.value) {
    bookId.value = books.value[0].id
  }
}

async function loadAll() {
  if (!bookId.value) return
  const seq = ++loadSeq
  loading.value = true
  try {
    currentMonth.value = localMonth()
    const [trendRes, summaryRes] = await Promise.all([
      monthlyTrend(bookId.value, months.value),
      reportSummary(bookId.value, currentMonth.value)
    ])
    if (seq !== loadSeq) return
    trend.value = trendRes.data || []
    summary.value = summaryRes.data || { income: 0, expense: 0, balance: 0, categoryStats: [] }
    renderChart()
  } catch (e: any) {
    if (seq === loadSeq) toastError(e, '报表加载失败')
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!hasTrendData.value) {
    // 全空时不画"断崖线"，交给模板里的空态提示
    chart?.clear()
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  const monthsAxis = trend.value.map((i) => i.month)
  chart.setOption(
    {
      tooltip: { trigger: 'axis', valueFormatter: (v: number) => `¥ ${formatMoney(v)}` },
      legend: { top: 0, data: ['收入', '支出', '结余'] },
      grid: { left: 60, right: 24, top: 46, bottom: 36 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: monthsAxis,
        axisLabel: { formatter: (v: string) => `${Number(v.slice(5))}月` }
      },
      yAxis: {
        type: 'value',
        axisLabel: { formatter: (v: number) => (v >= 10000 ? `${v / 10000}万` : `${v}`) }
      },
      series: [
        {
          name: '收入',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          itemStyle: { color: '#67c23a' },
          areaStyle: { opacity: 0.08 },
          data: trend.value.map((i) => i.income)
        },
        {
          name: '支出',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          itemStyle: { color: '#f56c6c' },
          areaStyle: { opacity: 0.08 },
          data: trend.value.map((i) => i.expense)
        },
        {
          name: '结余',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          itemStyle: { color: '#409eff' },
          data: trend.value.map((i) => i.balance)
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
  window.addEventListener('resize', handleResize)
  await loadBooks()
  await loadAll()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div>
    <div class="card">
      <div class="page-toolbar">
        <el-select v-model="bookId" placeholder="请选择账套" style="width: 160px" @change="loadAll">
          <el-option v-for="b in books" :key="b.id" :label="b.bookName" :value="b.id" />
        </el-select>

        <el-select v-model="months" style="width: 130px" @change="loadAll">
          <el-option label="近 6 个月" :value="6" />
          <el-option label="近 12 个月" :value="12" />
          <el-option label="近 24 个月" :value="24" />
        </el-select>

        <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新</el-button>
        <div class="spacer"></div>
        <span class="text-muted">分类排行统计月份：{{ currentMonth }}</span>
      </div>

      <div class="stat-row">
        <div class="stat-card income">
          <div class="stat-label">当月收入</div>
          <div class="stat-value">¥ {{ formatMoney(summary.income) }}</div>
        </div>
        <div class="stat-card expense">
          <div class="stat-label">当月支出</div>
          <div class="stat-value">¥ {{ formatMoney(summary.expense) }}</div>
        </div>
        <div class="stat-card balance">
          <div class="stat-label">当月结余</div>
          <div class="stat-value">¥ {{ formatMoney(summary.balance) }}</div>
        </div>
      </div>

      <div class="chart-wrap">
        <div ref="chartRef" class="trend-chart"></div>
        <el-empty
          v-if="!hasTrendData"
          class="chart-empty"
          description="所选账套近几个月还没有收支记录，记一笔后这里会显示走势"
        />
      </div>
    </div>

    <div class="card">
      <div class="card-title">当月支出分类排行</div>
      <el-table
        :data="expenseRanking"
        border
        stripe
        show-summary
        :summary-method="rankingSummary"
        style="width: 100%"
        empty-text="当月暂无支出"
      >
        <el-table-column type="index" label="#" width="60" />
        <el-table-column prop="name" label="分类" width="140" />
        <el-table-column label="金额" width="150" align="right">
          <template #default="{ row }">
            <span class="money-expense">¥ {{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="占比" width="110" align="right">
          <template #default="{ row }">{{ row.percent.toFixed(1) }}%</template>
        </el-table-column>
        <el-table-column label="对比" min-width="200">
          <template #default="{ row }">
            <el-progress :percentage="Number(row.barPercent.toFixed(1))" :show-text="false" :stroke-width="12" />
          </template>
        </el-table-column>
      </el-table>
    </div>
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

.stat-row {
  display: flex;
  gap: 16px;
  margin-bottom: 8px;
}

.stat-card {
  flex: 1;
  border-radius: 8px;
  padding: 14px 18px;
  background: #f6f8fa;
  border-left: 4px solid #409eff;
}

.stat-card.income {
  border-left-color: #67c23a;
}

.stat-card.expense {
  border-left-color: #f56c6c;
}

.stat-card.balance {
  border-left-color: #409eff;
}

.stat-label {
  color: #909399;
  font-size: 13px;
}

.stat-value {
  margin-top: 6px;
  font-size: 22px;
  font-weight: 600;
  color: #303133;
}

.trend-chart {
  width: 100%;
  height: 360px;
}

/* 图表空态：覆盖在图表区域上，避免出现一条贴底的直线被误读成数据异常 */
.chart-wrap {
  position: relative;
}

.chart-empty {
  position: absolute;
  inset: 0;
  background: rgba(255, 255, 255, 0.92);
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 12px;
}
</style>
