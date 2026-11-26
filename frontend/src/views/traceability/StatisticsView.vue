<template>
  <div class="page-container">
    <h2>统计分析</h2>

    <div class="search-card">
      <el-form inline>
        <el-form-item label="复核日期">
          <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始日期" end-placeholder="结束日期"
                          style="width:260px" @change="loadQuality"/>
        </el-form-item>
        <el-form-item><el-button @click="resetRange">重置</el-button></el-form-item>
      </el-form>
    </div>

    <div class="stat-grid">
      <div class="stat-card" v-for="item in cards" :key="item.label">
        <span class="stat-value">{{ item.value }}</span>
        <span class="stat-label">{{ item.label }}</span>
      </div>
    </div>

    <div class="stat-grid" style="margin-top:16px">
      <div class="stat-card">
        <span class="stat-value">{{ quality?.arrivalCount ?? 0 }}</span>
        <span class="stat-label">到货单数</span>
      </div>
      <div class="stat-card">
        <span class="stat-value">{{ quality?.workOrderCompleted ?? 0 }}</span>
        <span class="stat-label">已完成工单</span>
      </div>
      <div class="stat-card">
        <span class="stat-value">{{ quality?.workOrderReworking ?? 0 }}</span>
        <span class="stat-label">返工中工单</span>
      </div>
      <div class="stat-card">
        <span class="stat-value">{{ quality?.workOrderTerminated ?? 0 }}</span>
        <span class="stat-label">已终止工单</span>
      </div>
      <div class="stat-card">
        <span class="stat-value">{{ quality?.reworkQuantity ?? 0 }}</span>
        <span class="stat-label">返工数量</span>
      </div>
      <div class="stat-card">
        <span class="stat-value">{{ quality?.scrapQuantity ?? 0 }}</span>
        <span class="stat-label">报废数量</span>
      </div>
    </div>

    <div class="table-card" style="margin-top:20px">
      <h3 class="section-title">来料质量</h3>
      <div class="quality-row">
        <div class="quality-item">
          <span class="quality-value">{{ quality?.passRate ?? 0 }}%</span>
          <span class="stat-label">复核合格率</span>
        </div>
        <div class="quality-item">
          <span class="quality-value">{{ quality?.inspectionTotal ?? 0 }}</span>
          <span class="stat-label">已复核批次</span>
        </div>
        <div class="quality-item">
          <span class="quality-value">{{ quality?.qualifiedCount ?? 0 }}</span>
          <span class="stat-label">合格</span>
        </div>
        <div class="quality-item">
          <span class="quality-value">{{ quality?.unqualifiedCount ?? 0 }}</span>
          <span class="stat-label">不合格</span>
        </div>
        <div class="quality-item">
          <span class="quality-value">{{ quality?.onHoldCount ?? 0 }}</span>
          <span class="stat-label">暂停使用</span>
        </div>
      </div>

      <h3 class="section-title" style="margin-top:20px">批次质量状态</h3>
      <el-table :data="qualityStatusRows" size="small" border empty-text="暂无记录">
        <el-table-column prop="label" label="质量状态" min-width="220"/>
        <el-table-column prop="count" label="批次数" min-width="140" align="right"/>
        <el-table-column label="占比" min-width="160" align="right">
          <template #default="{ row }">{{ share(row.count, qualityTotal) }}</template>
        </el-table-column>
      </el-table>

      <h3 class="section-title" style="margin-top:20px">批次流转状态</h3>
      <el-table :data="batchStatusRows" size="small" border empty-text="暂无记录">
        <el-table-column prop="label" label="流转状态" min-width="220"/>
        <el-table-column prop="count" label="批次数" min-width="140" align="right"/>
        <el-table-column label="占比" min-width="160" align="right">
          <template #default="{ row }">{{ share(row.count, batchTotal) }}</template>
        </el-table-column>
      </el-table>

      <h3 class="section-title" style="margin-top:20px">缺陷类别分布</h3>
      <el-table :data="defectClassRows" size="small" border empty-text="暂无记录">
        <el-table-column prop="label" label="缺陷类别" min-width="220"/>
        <el-table-column prop="count" label="检出框数" min-width="140" align="right"/>
        <el-table-column label="占比" min-width="160" align="right">
          <template #default="{ row }">{{ share(row.count, defectTotal) }}</template>
        </el-table-column>
      </el-table>

      <p class="hint">
        合格率口径：按批次取最新一次有效复核结论，“合格”批次 ÷（合格 + 不合格）批次；
        暂停使用单独统计，不计入合格率。日期范围按复核时间筛选。
      </p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getOverview, getQuality } from '@/api/statistics'
import { BATCH_INSPECTION_STATUS, BATCH_QUALITY_STATUS } from '@/utils/constants'

const overview = ref({})
const quality = ref({})
const dateRange = ref([])

const cards = computed(() => [
  { label: '采购订单', value: overview.value.purchaseOrderCount ?? 0 },
  { label: '待检批次', value: overview.value.pendingInspectionCount ?? 0 },
  { label: '生产中/待质检工单', value: overview.value.workOrderInProgress ?? 0 },
  { label: '待入库成品批次', value: overview.value.finishedBatchPendingInbound ?? 0 },
  { label: '原材料可用库存', value: Number(overview.value.materialStock ?? 0).toFixed(2) },
  { label: '成品可用库存', value: Number(overview.value.finishedStock ?? 0).toFixed(2) },
  { label: '销售订单', value: overview.value.salesOrderCount ?? 0 },
  { label: '待处理售后', value: overview.value.afterSalesPending ?? 0 },
])

const batchStatusRows = computed(() => {
  const counts = quality.value.batchStatusCount || {}
  return Object.entries(counts).map(([status, count]) => ({
    status,
    label: BATCH_INSPECTION_STATUS[status]?.label || status,
    count,
  }))
})

const qualityStatusRows = computed(() => {
  const counts = quality.value.qualityStatusCount || {}
  return Object.entries(counts).map(([status, count]) => ({
    status,
    label: BATCH_QUALITY_STATUS[status]?.label || status,
    count,
  }))
})

const defectClassRows = computed(() => {
  const counts = quality.value.defectClassCount || {}
  return Object.entries(counts)
    .map(([name, count]) => ({ label: name, count }))
    .sort((a, b) => Number(b.count) - Number(a.count))
})

const batchTotal = computed(() =>
  batchStatusRows.value.reduce((sum, row) => sum + Number(row.count || 0), 0))
const qualityTotal = computed(() =>
  qualityStatusRows.value.reduce((sum, row) => sum + Number(row.count || 0), 0))
const defectTotal = computed(() =>
  defectClassRows.value.reduce((sum, row) => sum + Number(row.count || 0), 0))

function share(count, total) {
  if (!total) return '—'
  return `${(Number(count || 0) / total * 100).toFixed(1)}%`
}

async function loadQuality() {
  const params = {}
  if (dateRange.value?.[0]) params.startDate = dateRange.value[0]
  if (dateRange.value?.[1]) params.endDate = dateRange.value[1]
  const q = await getQuality(params)
  quality.value = q.data || {}
}

function resetRange() {
  dateRange.value = []
  loadQuality()
}

onMounted(async () => {
  const [o] = await Promise.all([getOverview(), loadQuality()])
  overview.value = o.data || {}
})
</script>

<style scoped>
.stat-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 1px; background: var(--color-border);
  border: 1px solid var(--color-border); border-radius: var(--radius-lg); overflow: hidden; }
.stat-card { background: var(--color-surface); padding: 24px; display: flex; flex-direction: column; gap: 6px; }
.stat-value { font-size: 26px; font-weight: 600; color: var(--color-text); }
.stat-label { font-size: 12px; color: var(--color-text-secondary); }
.section-title { margin: 0 0 16px; font-size: 14px; font-weight: 600; }
.quality-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.quality-item { display: flex; flex-direction: column; gap: 6px; padding: 16px; background: #f7f8fa; border-radius: var(--radius-md); }
.quality-value { font-size: 22px; font-weight: 600; color: var(--color-primary); }
.hint { margin: 14px 0 0; font-size: 12px; color: var(--color-text-secondary); }
@media (max-width: 1000px) { .stat-grid, .quality-row { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 560px) {
  .stat-card, .quality-item { padding: 16px; }
  .stat-value { font-size: 20px; }
  .quality-value { font-size: 18px; }
}
</style>