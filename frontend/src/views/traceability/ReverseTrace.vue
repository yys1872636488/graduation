<template>
  <div class="page-container">
    <h2>反向追溯</h2>

    <div class="search-card">
      <el-form inline @submit.prevent>
        <el-form-item label="成品批次号">
          <el-input v-model="batchNo" placeholder="如 FB-20261022-001" clearable style="width:260px" @keyup.enter="search"/>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="search">追溯</el-button>
        </el-form-item>
      </el-form>
    </div>

    <template v-if="data">
      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">成品批次</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="成品批次号">{{ data.finishedBatch?.batchNo }}</el-descriptions-item>
          <el-descriptions-item label="生产工单">{{ data.workOrder?.workOrderNo }}</el-descriptions-item>
          <el-descriptions-item label="产品/SKU">
            {{ data.workOrder?.productName }} / {{ data.workOrder?.skuCode }}
          </el-descriptions-item>
          <el-descriptions-item label="数量">{{ data.finishedBatch?.quantity }}</el-descriptions-item>
          <el-descriptions-item label="生产日期">{{ data.finishedBatch?.productionDate }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="fbMeta(data.finishedBatch?.status).type" size="small">
              {{ fbMeta(data.finishedBatch?.status).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="操作">
            <el-button link type="primary" @click="goFinishedBatch(data.finishedBatch?.batchNo)">查看成品批次</el-button>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">生产工单与成品质检</h3>
        <p class="muted">
          工单状态：{{ woMeta(data.workOrder?.status).label }}；
          计划 {{ data.workOrder?.plannedQuantity }}，已完成 {{ data.workOrder?.completedQuantity }}，
          合格 {{ data.workOrder?.qualifiedQuantity }}。
        </p>
        <el-button link type="primary" @click="goWorkOrder">查看工单详情</el-button>
        <el-table :data="data.workOrder?.inspections || []" size="small" border empty-text="暂无记录">
          <el-table-column prop="inspectionNo" label="成品质检单号" min-width="200"/>
          <el-table-column prop="inspectedQuantity" label="送检" width="80"/>
          <el-table-column prop="qualifiedQuantity" label="合格" width="80"/>
          <el-table-column prop="unqualifiedQuantity" label="不合格" width="90"/>
          <el-table-column prop="inspector" label="检验人" width="100"/>
          <el-table-column prop="inspectionTime" label="检验时间" min-width="165"/>
        </el-table>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">领料明细</h3>
        <el-table v-if="issueRows.length" :data="issueRows" size="small" border empty-text="暂无记录">
          <el-table-column prop="issueNo" label="领料单号" width="170"/>
          <el-table-column prop="batchNo" label="原材料批次" width="170"/>
          <el-table-column label="原材料" min-width="140">
            <template #default="{row}">{{ row.materialCode }} {{ row.materialName }}</template>
          </el-table-column>
          <el-table-column prop="quantity" label="领料数量" width="100"/>
          <el-table-column prop="returnedQuantity" label="已退" width="80"/>
          <el-table-column prop="unit" label="单位" width="70"/>
        </el-table>
        <el-empty v-else description="暂无领料记录"/>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">生产进度</h3>
        <el-table v-if="progressRows.length" :data="progressRows" size="small" border empty-text="暂无记录">
          <el-table-column prop="progressDate" label="日期" width="110"/>
          <el-table-column prop="processName" label="工序" width="100"/>
          <el-table-column prop="completedQuantity" label="累计完成" width="100"/>
          <el-table-column prop="progressPercent" label="进度%" width="90"/>
          <el-table-column prop="recorder" label="登记人" width="100"/>
          <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip/>
        </el-table>
        <el-empty v-else description="暂无生产进度"/>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">原材料来源</h3>
        <el-table :data="data.materialBatches || []" size="small" border empty-text="暂无记录">
          <el-table-column label="原材料批次" width="180">
            <template #default="{row}">{{ row.batch?.batchNo }}</template>
          </el-table-column>
          <el-table-column label="原材料" min-width="150">
            <template #default="{row}">{{ row.batch?.materialCode }} {{ row.batch?.materialName }}</template>
          </el-table-column>
          <el-table-column label="供应商" min-width="140">
            <template #default="{row}">{{ row.batch?.supplierName }}</template>
          </el-table-column>
          <el-table-column label="采购订单" width="170">
            <template #default="{row}">{{ row.batch?.orderNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="使用数量" width="100">
            <template #default="{row}">{{ row.usedQuantity }} {{ row.batch?.unit }}</template>
          </el-table-column>
          <el-table-column label="来料结论" width="110">
            <template #default="{row}">
              <el-tag :type="batchMeta(row.inspection?.records?.[0]?.conclusion).type" size="small">
                {{ batchMeta(row.inspection?.records?.[0]?.conclusion).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="到货单" width="160">
            <template #default="{row}">{{ row.batch?.arrivalNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="到货日期" width="110">
            <template #default="{row}">{{ row.batch?.arrivalDate || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="{row}">
              <el-button link type="primary" @click="goMaterialBatch(row.batch?.batchNo)">查看批次</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">销售发货</h3>
        <el-table :data="data.shipments || []" size="small" border empty-text="暂无记录">
          <el-table-column prop="shipmentNo" label="发货单号" width="180"/>
          <el-table-column prop="shipmentDate" label="发货日期" width="110"/>
          <el-table-column prop="logisticsNo" label="物流单号" min-width="140"/>
          <el-table-column prop="operator" label="经办人" width="100"/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="goShipmentTrace(row.shipmentNo)">查看发货单</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-table :data="data.salesOrders || []" size="small" border style="margin-top:12px" empty-text="暂无记录">
          <el-table-column prop="orderNo" label="销售订单号" width="180"/>
          <el-table-column prop="customerName" label="客户" min-width="140"/>
          <el-table-column prop="orderDate" label="下单日期" width="110"/>
          <el-table-column prop="status" label="状态" width="140"/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="goOrderTrace(row.orderNo)">查看订单</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="table-card" style="margin-top:16px">
        <h3 class="section-title">售后记录</h3>
        <el-table :data="data.afterSales || []" size="small" border empty-text="暂无记录">
          <el-table-column prop="recordNo" label="售后单号" width="180"/>
          <el-table-column prop="type" label="类型" width="90"/>
          <el-table-column prop="applyDate" label="申请日期" width="110"/>
          <el-table-column label="状态" width="110">
            <template #default="{row}"><el-tag :type="asMeta(row.status).type" size="small">{{ asMeta(row.status).label }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="conclusion" label="处理结论" min-width="180" show-overflow-tooltip/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="goAfterSalesTrace(row.recordNo)">查看售后</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </template>

    <el-empty v-if="!data && !loading" description="输入成品批次号开始追溯"/>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getFinishedTrace } from '@/api/traceability'
import { BATCH_INSPECTION_STATUS, WORK_ORDER_STATUS, FINISHED_BATCH_STATUS, AFTER_SALES_STATUS } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const batchNo = ref('FB-20261022-001')
const data = ref(null)
const loading = ref(false)
const issueRows = computed(() => (data.value?.workOrder?.issues || []).flatMap(issue =>
  (issue.items || []).map(item => ({ ...item, issueNo: issue.issueNo }))))
const progressRows = computed(() => data.value?.workOrder?.progressRecords || [])

function goWorkOrder() {
  const no = data.value?.workOrder?.workOrderNo
  if (no) router.push({ path: '/production/orders', query: { keyword: no } })
}
function goMaterialBatch(batchNo) {
  if (batchNo) router.push({ path: '/procurement/batches', query: { keyword: batchNo } })
}
function goShipmentTrace(shipmentNo) {
  if (shipmentNo) router.push({ path: '/traceability/detail', query: { type: 'shipment', no: shipmentNo } })
}
function goOrderTrace(orderNo) {
  if (orderNo) router.push({ path: '/traceability/detail', query: { type: 'order', no: orderNo } })
}
function goAfterSalesTrace(recordNo) {
  if (recordNo) router.push({ path: '/traceability/detail', query: { type: 'afterSales', no: recordNo } })
}
function goFinishedBatch(batchNo) {
  if (batchNo) router.push({ path: '/production/qc', query: { batchNo } })
}

function batchMeta(status) { return BATCH_INSPECTION_STATUS[status] || { label: status || '—', type: 'info' } }
function woMeta(status) { return WORK_ORDER_STATUS[status] || { label: status || '—', type: 'info' } }
function fbMeta(status) { return FINISHED_BATCH_STATUS[status] || { label: status || '—', type: 'info' } }
function asMeta(status) { return AFTER_SALES_STATUS[status] || { label: status || '—', type: 'info' } }

async function search() {
  if (!batchNo.value) { ElMessage.warning('请输入成品批次号'); return }
  loading.value = true
  try {
    const r = await getFinishedTrace(batchNo.value.trim())
    data.value = r.data
    if (!r.data) ElMessage.warning('未找到该成品批次')
  } catch {
    data.value = null
  } finally { loading.value = false }
}

onMounted(() => {
  if (route.query.batchNo) {
    batchNo.value = String(route.query.batchNo)
    search()
  }
})
</script>

<style scoped>
.section-title { margin: 0 0 12px; font-size: 14px; font-weight: 600; }
.muted { font-size: 12px; color: var(--color-text-secondary); margin-bottom: 8px; }
</style>