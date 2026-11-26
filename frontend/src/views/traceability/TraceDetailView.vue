<template>
  <div class="page-container">
    <h2>追溯详情</h2>

    <div v-if="loading" v-loading="loading" style="height:120px"></div>

    <template v-if="data">
      <div v-if="data.salesOrder" class="table-card">
        <h3 class="section-title">销售订单</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="订单号">{{ data.salesOrder.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="客户">{{ data.salesOrder.customerName }}</el-descriptions-item>
          <el-descriptions-item label="下单日期">{{ data.salesOrder.orderDate }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ data.salesOrder.status }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ data.salesOrder.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="data.salesOrderItems || []" size="small" border style="margin-top:12px" empty-text="暂无记录">
          <el-table-column prop="skuId" label="SKU ID" width="100"/>
          <el-table-column prop="quantity" label="数量" width="100"/>
          <el-table-column prop="shippedQuantity" label="已发货" width="100"/>
          <el-table-column prop="unitPrice" label="单价" width="110"/>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip/>
        </el-table>
      </div>

      <div v-if="data.shipment" class="table-card">
        <h3 class="section-title">发货单</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="发货单号">{{ data.shipment.shipmentNo }}</el-descriptions-item>
          <el-descriptions-item label="发货日期">{{ data.shipment.shipmentDate }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ data.shipment.status }}</el-descriptions-item>
          <el-descriptions-item label="物流单号">{{ data.shipment.logisticsNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="经办人">{{ data.shipment.operator || '—' }}</el-descriptions-item>
          <el-descriptions-item label="物流备注">{{ data.shipment.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="data.shipments" class="table-card">
        <h3 class="section-title">发货记录</h3>
        <el-table :data="data.shipments" size="small" border empty-text="暂无记录">
          <el-table-column prop="shipmentNo" label="发货单号" width="180"/>
          <el-table-column prop="shipmentDate" label="发货日期" width="110"/>
          <el-table-column prop="logisticsNo" label="物流单号" min-width="140"/>
          <el-table-column prop="operator" label="经办人" width="100"/>
          <el-table-column prop="status" label="状态" width="100"/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="openShipment(row.shipmentNo)">查看发货单</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-if="data.finishedBatches" class="table-card">
        <h3 class="section-title">成品批次</h3>
        <el-table :data="data.finishedBatches" size="small" border empty-text="暂无记录">
          <el-table-column prop="batchNo" label="成品批次号" width="180"/>
          <el-table-column prop="quantity" label="数量" width="90"/>
          <el-table-column prop="productionDate" label="生产日期" width="110"/>
          <el-table-column prop="status" label="状态" width="110"/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="openFinishedTrace(row.batchNo)">反向追溯</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-if="data.afterSalesRecord" class="table-card">
        <h3 class="section-title">售后单</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="售后单号">{{ data.afterSalesRecord.recordNo }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ data.afterSalesRecord.type }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ data.afterSalesRecord.status }}</el-descriptions-item>
          <el-descriptions-item label="申请日期">{{ data.afterSalesRecord.applyDate }}</el-descriptions-item>
          <el-descriptions-item label="退货数量">{{ data.afterSalesRecord.returnQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="验收数量">{{ data.afterSalesRecord.acceptedQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="处理结论" :span="2">{{ data.afterSalesRecord.conclusion || '—' }}</el-descriptions-item>
          <el-descriptions-item label="问题描述" :span="2">{{ data.afterSalesRecord.description || '—' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="data.afterSales" class="table-card">
        <h3 class="section-title">售后记录</h3>
        <el-table :data="data.afterSales" size="small" border empty-text="暂无记录">
          <el-table-column prop="recordNo" label="售后单号" width="180"/>
          <el-table-column prop="type" label="类型" width="90"/>
          <el-table-column prop="applyDate" label="申请日期" width="110"/>
          <el-table-column prop="status" label="状态" width="110"/>
          <el-table-column prop="description" label="问题描述" min-width="180" show-overflow-tooltip/>
          <el-table-column label="操作" width="110">
            <template #default="{row}">
              <el-button link type="primary" @click="openAfterSales(row.recordNo)">查看售后</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-if="data.afterSalesItems?.length" class="table-card">
        <h3 class="section-title">退货明细</h3>
        <el-table :data="data.afterSalesItems" size="small" border empty-text="暂无记录">
          <el-table-column prop="finishedBatchId" label="成品批次ID" width="120"/>
          <el-table-column prop="quantity" label="退货数量" width="100"/>
          <el-table-column prop="disposition" label="处置方式" width="140"/>
        </el-table>
      </div>
    </template>

    <el-empty v-if="!data && !loading" description="缺少追溯对象"/>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getOrderTrace, getShipmentTrace, getAfterSalesTrace } from '@/api/traceability'

const route = useRoute()
const router = useRouter()
const data = ref(null)
const loading = ref(false)

async function load() {
  const type = String(route.query.type || '')
  const no = String(route.query.no || '')
  if (!no) {
    ElMessage.warning('缺少追溯编号')
    return
  }
  loading.value = true
  try {
    let r
    if (type === 'order') r = await getOrderTrace(no)
    else if (type === 'shipment') r = await getShipmentTrace(no)
    else if (type === 'afterSales') r = await getAfterSalesTrace(no)
    else {
      ElMessage.warning('未知的追溯类型')
      return
    }
    data.value = r.data
  } finally {
    loading.value = false
  }
}

function openShipment(shipmentNo) {
  router.push({ path: '/traceability/detail', query: { type: 'shipment', no: shipmentNo } })
}
function openAfterSales(recordNo) {
  router.push({ path: '/traceability/detail', query: { type: 'afterSales', no: recordNo } })
}
function openFinishedTrace(batchNo) {
  router.push({ path: '/traceability/reverse', query: { batchNo } })
}

onMounted(load)
</script>

<style scoped>
.section-title { margin: 0 0 12px; font-size: 14px; font-weight: 600; }
.table-card { margin-bottom: 16px; }
</style>