<template>
  <div class="page-container">
    <div class="page-header">
      <h2>售后管理</h2>
      <el-button type="primary" v-if="has('after-sales:handle')" @click="openCreate">新增售后</el-button>
    </div>

    <div class="search-card">
      <el-form :model="query" inline>
        <el-form-item><el-input v-model="query.keyword" placeholder="售后单号" clearable style="width:180px" @keyup.enter="search"/></el-form-item>
        <el-form-item>
          <el-select v-model="query.status" placeholder="状态" clearable style="width:130px">
            <el-option v-for="(meta, key) in AFTER_SALES_STATUS" :key="key" :label="meta.label" :value="key"/>
          </el-select>
        </el-form-item>
        <el-form-item v-if="routeStatuses">
          <el-tag closable @close="clearRouteStatuses">{{ routeStatusesLabel }}</el-tag>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </div>

    <div class="table-card" style="margin-top:16px">
      <el-table :data="data" v-loading="loading" stripe>
        <el-table-column prop="recordNo" label="售后单号" width="165"/>
        <el-table-column prop="orderNo" label="销售订单" width="165"/>
        <el-table-column label="类型" width="80" align="center"><template #default="{row}">{{ typeLabel(row.type) }}</template></el-table-column>
        <el-table-column prop="applyDate" label="申请日期" width="100" align="center"/>
        <el-table-column label="状态" width="95" align="center"><template #default="{row}"><el-tag :type="statusMeta(row.status).type" size="small">{{ statusMeta(row.status).label }}</el-tag></template></el-table-column>
        <el-table-column label="退货数量" width="95" align="right"><template #default="{row}">{{ row.returnQuantity ?? 0 }}</template></el-table-column>
        <el-table-column label="已验收" width="90" align="right"><template #default="{row}">{{ row.acceptedQuantity ?? 0 }}</template></el-table-column>
        <el-table-column prop="handler" label="经办人" width="90" align="center"><template #default="{row}">{{ row.handler || '—' }}</template></el-table-column>
        <el-table-column prop="conclusion" label="处理结论" min-width="150" show-overflow-tooltip/>
        <el-table-column prop="createdAt" label="创建时间" width="150" align="center"/>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{row}">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="canProcess(row) && has('after-sales:handle')" link type="primary" @click="openProcess(row)">处理</el-button>
            <el-button v-if="['PENDING','PROCESSING'].includes(row.status) && has('after-sales:handle')"
                       link type="danger" @click="cancelAfterSalesRow(row)">撤销</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-footer">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10,20,50]" layout="total, sizes, prev, pager, next" @change="fetch"/>
      </div>
    </div>

    <el-dialog v-model="formVisible" title="新增售后" width="780px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="销售订单" prop="salesOrderId">
          <el-select v-model="form.salesOrderId" filterable placeholder="请选择销售订单" style="width:100%" @change="onOrderChange">
            <el-option v-for="order in orders" :key="order.id" :label="`${order.orderNo} · ${order.customerName}`" :value="order.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="发货单" prop="shipmentId">
          <el-select v-model="form.shipmentId" filterable placeholder="请选择已发货的发货单" style="width:100%" @change="onShipmentChange">
            <el-option v-for="shipment in shipmentOptions" :key="shipment.id"
                       :label="`${shipment.shipmentNo} · ${shipment.shipmentDate}`" :value="shipment.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="售后类型" prop="type">
          <el-select v-model="form.type" style="width:180px">
            <el-option v-for="item in AFTER_SALES_TYPES" :key="item.value" :label="item.label" :value="item.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="申请日期" prop="applyDate">
          <el-date-picker v-model="form.applyDate" type="date" value-format="YYYY-MM-DD" style="width:180px"/>
        </el-form-item>
        <el-form-item label="问题描述">
          <el-input v-model="form.description" type="textarea" :rows="3"/>
        </el-form-item>
        <el-form-item label="经办人" prop="handler"><el-input v-model="form.handler" maxlength="50" placeholder="默认当前登录人，可修改" style="width:180px"/></el-form-item>
        <el-form-item v-if="form.type === 'RETURN'" label="退货明细">
          <div class="return-box">
            <el-table :data="returnItems" size="small" border>
              <el-table-column prop="batchNo" label="成品批次" min-width="160"/>
              <el-table-column label="已发数量" width="90" align="right"><template #default="{row}">{{ row.shippedQuantity }}</template></el-table-column>
              <el-table-column label="已退数量" width="90" align="right"><template #default="{row}">{{ row.returnedQuantity }}</template></el-table-column>
              <el-table-column label="可退数量" width="90" align="right"><template #default="{row}">{{ row.returnableQuantity }}</template></el-table-column>
              <el-table-column label="本次退货" width="140">
                <template #default="{row}">
                  <el-input-number v-model="row.quantity" :min="0" :max="row.returnableQuantity"
                                   :precision="2" :controls="false" style="width:100%"/>
                </template>
              </el-table-column>
            </el-table>
            <p v-if="!returnItems.length" class="muted">该发货单没有可退批次</p>
            <p v-else class="muted">退货将退入原成品批次库存仓库；验收合格后才恢复可用库存。</p>
          </div>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="formVisible=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="processVisible" title="处理售后" width="700px" @closed="resetProcessForm">
      <el-form ref="processFormRef" :model="processForm" :rules="processRules" label-width="100px">
        <el-form-item label="售后单号">{{ current?.recordNo }}</el-form-item>
        <el-form-item label="处理状态" prop="status">
          <el-select v-model="processForm.status" style="width:220px">
            <el-option v-for="item in processStatusOptions" :key="item.value" :label="item.label" :value="item.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="处理结论"><el-input v-model="processForm.conclusion" type="textarea" :rows="2"/></el-form-item>
        <el-form-item label="验收结果" :required="isFinalProcess">
          <el-input v-model="processForm.acceptanceResult" placeholder="最终状态必填，如：验收合格/外观不符"/>
        </el-form-item>
        <el-form-item label="经办人" prop="handler"><el-input v-model="processForm.handler" maxlength="50" placeholder="默认当前登录人，可修改" style="width:180px"/></el-form-item>
        <el-form-item label="备注"><el-input v-model="processForm.remark" type="textarea" :rows="2"/></el-form-item>
        <el-form-item v-if="isFinalProcess && processItems.length" label="处置明细">
          <div class="return-box">
            <el-table :data="processItems" size="small" border>
              <el-table-column prop="finishedBatchNo" label="成品批次" min-width="150"/>
              <el-table-column prop="quantity" label="退货数量" width="95" align="right"/>
              <el-table-column label="处置方式" min-width="210">
                <template #default="{row}">
                  <el-select v-model="row.disposition" placeholder="请选择" style="width:100%">
                    <el-option v-for="item in AFTER_SALES_DISPOSITIONS" :key="item.value"
                               :label="item.label" :value="item.value"/>
                  </el-select>
                </template>
              </el-table-column>
            </el-table>
            <p class="muted">“验收合格，恢复库存”写售后退货入库流水；维修/隔离/报废只写隔离流水，不恢复可用库存。</p>
          </div>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="processVisible=false">取消</el-button><el-button type="primary" :loading="saving" @click="saveProcess">保存</el-button></template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="售后详情" size="620px">
      <div v-if="detailRecord" class="drawer-body">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="售后单号">{{ detailRecord.recordNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusMeta(detailRecord.status).type" size="small">{{ statusMeta(detailRecord.status).label }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="销售订单">{{ detailRecord.orderNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="发货单">{{ detailRecord.shipmentNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="售后类型">{{ typeLabel(detailRecord.type) }}</el-descriptions-item>
          <el-descriptions-item label="申请日期">{{ detailRecord.applyDate }}</el-descriptions-item>
          <el-descriptions-item label="退货数量">{{ detailRecord.returnQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="已验收">{{ detailRecord.acceptedQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="退回仓库">{{ detailRecord.warehouseName || detailRecord.warehouseId || '—' }}</el-descriptions-item>
          <el-descriptions-item label="经办人">{{ detailRecord.handler || '—' }}</el-descriptions-item>
          <el-descriptions-item label="处理结论" :span="2">{{ detailRecord.conclusion || '—' }}</el-descriptions-item>
          <el-descriptions-item label="验收结果" :span="2">{{ detailRecord.acceptanceResult || '—' }}</el-descriptions-item>
          <el-descriptions-item label="问题描述" :span="2">{{ detailRecord.description || '—' }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="section-title">退货明细</h4>
        <el-table :data="detailRecord.items || []" size="small" border>
          <el-table-column prop="finishedBatchNo" label="成品批次" min-width="150"/>
          <el-table-column prop="quantity" label="退货数量" width="100" align="right"/>
          <el-table-column label="处置方式" width="130"><template #default="{row}">{{ dispositionLabel(row.disposition) }}</template></el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{row}">
              <el-button v-if="row.finishedBatchNo" link type="primary" @click="goTrace(row.finishedBatchNo)">追溯</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="detail-actions">
          <el-button v-if="detailRecord.shipmentNo" @click="goShipment(detailRecord)">查看发货单</el-button>
          <el-button v-if="firstBatchNo(detailRecord) && has('production:qc')" @click="goBatch(detailRecord)">查看成品批次</el-button>
          <el-button v-if="firstBatchNo(detailRecord)" type="primary" plain @click="goTrace(firstBatchNo(detailRecord))">反向追溯</el-button>
          <el-button v-if="detailRecord.recordNo" type="primary" @click="goAfterSalesTrace(detailRecord)">追溯售后单</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { AFTER_SALES_TYPES, AFTER_SALES_STATUS, AFTER_SALES_DISPOSITIONS } from '@/utils/constants'
import { listAfterSales, createAfterSales, processAfterSales, cancelAfterSales, listSalesOrders, listShipments } from '@/api/sales'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const has = permission => userStore.hasPermission(permission)
const operatorName = () => userStore.userInfo?.realName || userStore.userInfo?.username || ''

const loading = ref(false), saving = ref(false)
const data = ref([]), total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '', status: '' })
const routeStatuses = ref('')
const routeStatusesLabel = computed(() =>
  routeStatuses.value
    ? routeStatuses.value.split(',').map(s => AFTER_SALES_STATUS[s]?.label || s).join(' / ')
    : '')
const orders = ref([]), shipments = ref([])
const returnItems = ref([]), processItems = ref([])
const formVisible = ref(false), formRef = ref(null)
const processVisible = ref(false), processFormRef = ref(null), current = ref(null)
const detailVisible = ref(false), detailRecord = ref(null)
const form = reactive({
  salesOrderId: null, shipmentId: null, type: 'RETURN',
  applyDate: '', description: '', handler: '',
})
const processForm = reactive({
  status: '', conclusion: '', acceptanceResult: '', handler: '', remark: '',
})
const rules = {
  salesOrderId: [{ required: true, message: '请选择销售订单', trigger: 'change' }],
  shipmentId: [{ required: true, message: '请选择发货单', trigger: 'change' }],
  type: [{ required: true, message: '请选择售后类型', trigger: 'change' }],
  applyDate: [{ required: true, message: '请选择申请日期', trigger: 'change' }],
  handler: [
    { required: true, message: '请填写经办人', trigger: 'blur' },
    { max: 50, message: '经办人不能超过50个字符', trigger: 'blur' },
  ],
}
const processRules = {
  status: [{ required: true, message: '请选择处理状态', trigger: 'change' }],
  handler: [
    { required: true, message: '请填写经办人', trigger: 'blur' },
    { max: 50, message: '经办人不能超过50个字符', trigger: 'blur' },
  ],
}

const ALLOWED_TRANSITIONS = {
  PENDING: ['PROCESSING'],
  PROCESSING: ['PENDING_ACCEPTANCE'],
  PENDING_ACCEPTANCE: ['COMPLETED', 'CLOSED'],
}
const processStatusOptions = computed(() =>
  (ALLOWED_TRANSITIONS[current.value?.status] || []).map(value => ({
    value, label: AFTER_SALES_STATUS[value]?.label || value,
  })))
const isFinalProcess = computed(() => ['COMPLETED', 'CLOSED'].includes(processForm.status))
const shipmentOptions = computed(() =>
  shipments.value.filter(s => s.status === 'SHIPPED'
    && (!form.salesOrderId || s.orderId === form.salesOrderId)))

function typeLabel(type) { return AFTER_SALES_TYPES.find(item => item.value === type)?.label || type || '—' }
function dispositionLabel(value) { return AFTER_SALES_DISPOSITIONS.find(item => item.value === value)?.label || value || '—' }
function statusMeta(status) { return AFTER_SALES_STATUS[status] || { label: status || '未知', type: 'info' } }
function today() { const d = new Date(); const p = n => String(n).padStart(2, '0'); return `${d.getFullYear()}-${p(d.getMonth()+1)}-${p(d.getDate())}` }
function canProcess(row) { return (ALLOWED_TRANSITIONS[row.status] || []).length > 0 }

async function fetch() {
  loading.value = true
  try {
    const r = await listAfterSales({ page: query.page, size: query.size, keyword: query.keyword || undefined, status: routeStatuses.value || query.status || undefined })
    data.value = r.data.records; total.value = r.data.total
  } finally { loading.value = false }
}
function search() { if (query.status) routeStatuses.value = ''; query.page = 1; fetch() }
function resetQuery() { routeStatuses.value = ''; query.keyword = ''; query.status = ''; query.page = 1; fetch() }
function clearRouteStatuses() { routeStatuses.value = ''; query.page = 1; fetch() }

async function openCreate(presetShipmentId = null) {
  const [orderRes, shipmentRes] = await Promise.all([
    listSalesOrders({ page: 1, size: 1000 }),
    listShipments({ page: 1, size: 1000 }),
  ])
  orders.value = orderRes.data.records || []
  shipments.value = shipmentRes.data.records || []
  form.salesOrderId = null; form.shipmentId = null
  form.type = 'RETURN'; form.applyDate = today(); form.description = ''; form.handler = operatorName()
  returnItems.value = []
  if (presetShipmentId) {
    const shipmentId = Number(presetShipmentId)
    const shipment = shipments.value.find(s => s.id === shipmentId && s.status === 'SHIPPED')
    if (shipment) {
      form.salesOrderId = shipment.orderId
      form.shipmentId = shipment.id
      onShipmentChange(shipment.id)
    } else {
      ElMessage.warning('未找到已发货的发货单，可能已撤销或不存在')
    }
  }
  formVisible.value = true
}
function resetForm() {
  formRef.value?.clearValidate()
  returnItems.value = []
}
function onOrderChange() {
  form.shipmentId = null
  returnItems.value = []
}
function onShipmentChange(shipmentId) {
  const shipment = shipments.value.find(s => s.id === shipmentId)
  returnItems.value = (shipment?.items || [])
    .filter(item => Number(item.returnableQuantity) > 0)
    .map(item => ({
      shipmentItemId: item.id,
      finishedBatchId: item.finishedBatchId,
      batchNo: item.batchNo,
      shippedQuantity: Number(item.quantity || 0),
      returnedQuantity: Number(item.returnedQuantity || 0),
      returnableQuantity: Number(item.returnableQuantity || 0),
      quantity: 0,
    }))
}
async function save() {
  if (!await formRef.value.validate().catch(() => false)) return
  const payload = { ...form, items: [] }
  if (form.type === 'RETURN') {
    const items = returnItems.value.filter(item => Number(item.quantity) > 0)
    if (!items.length) { ElMessage.warning('请填写本次退货数量'); return }
    if (items.some(item => Number(item.quantity) > Number(item.returnableQuantity))) {
      ElMessage.warning('退货数量不能超过可退数量'); return
    }
    payload.items = items.map(item => ({
      shipmentItemId: item.shipmentItemId,
      finishedBatchId: item.finishedBatchId,
      quantity: item.quantity,
    }))
  }
  saving.value = true
  try {
    await createAfterSales(payload)
    ElMessage.success('售后记录已创建'); formVisible.value = false; fetch()
  } finally { saving.value = false }
}

function openProcess(row) {
  current.value = row
  const allowed = ALLOWED_TRANSITIONS[row.status] || []
  processForm.status = allowed[0] || ''
  processForm.conclusion = row.conclusion || ''
  processForm.acceptanceResult = row.acceptanceResult || ''
  processForm.handler = row.handler || operatorName()
  processForm.remark = row.remark || ''
  processItems.value = (row.items || []).map(item => ({
    id: item.id,
    finishedBatchNo: item.finishedBatchNo,
    quantity: Number(item.quantity || 0),
    disposition: item.disposition || 'RESTOCK',
  }))
  processVisible.value = true
}
function resetProcessForm() {
  processFormRef.value?.clearValidate()
  processItems.value = []
}
async function saveProcess() {
  if (!await processFormRef.value.validate().catch(() => false)) return
  if (isFinalProcess.value) {
    if (!processForm.acceptanceResult?.trim()) { ElMessage.warning('最终状态必须填写验收结果'); return }
    if (processItems.value.some(item => !item.disposition)) { ElMessage.warning('请为所有退货明细选择处置方式'); return }
  }
  saving.value = true
  try {
    const payload = {
      ...processForm,
      items: isFinalProcess.value
        ? processItems.value.map(item => ({ id: item.id, disposition: item.disposition }))
        : [],
    }
    await processAfterSales(current.value.id, payload)
    ElMessage.success('售后处理已保存'); processVisible.value = false; fetch()
  } finally { saving.value = false }
}

function openDetail(row) {
  detailRecord.value = row
  detailVisible.value = true
}
function goShipment(record) {
  if (!record.shipmentNo) return
  router.push({ path: '/sales/shipments', query: { keyword: record.shipmentNo } })
}
function firstBatchNo(record) {
  return record?.finishedBatchNo
    || (record?.items || []).find(item => item.finishedBatchNo)?.finishedBatchNo
    || ''
}
function goBatch(record) {
  const batchNo = firstBatchNo(record)
  if (!batchNo) return
  router.push({ path: '/production/qc', query: { batchNo } })
}
function goTrace(batchNo) {
  if (!batchNo) return
  router.push({ path: '/traceability/reverse', query: { batchNo } })
}
function goAfterSalesTrace(record) {
  if (!record?.recordNo) return
  router.push({ path: '/traceability/detail', query: { type: 'afterSales', no: record.recordNo } })
}

async function cancelAfterSalesRow(row) {
  const result = await ElMessageBox.prompt(
    `确定撤销售后单「${row.recordNo}」？`, '撤销售后',
    {
      confirmButtonText: '确认撤销', cancelButtonText: '取消', type: 'warning',
      inputPlaceholder: '撤销原因（必填，最多200字）',
      inputValidator: value => {
        if (!value || !value.trim()) return '请填写撤销原因'
        return value.trim().length <= 200 || '撤销原因不能超过200个字符'
      },
    },
  ).catch(() => null)
  if (!result) return
  await cancelAfterSales(row.id, result.value.trim())
  ElMessage.success('售后记录已撤销')
  fetch()
}

onMounted(async () => {
  const status = route.query.status ? String(route.query.status) : ''
  if (status.includes(',')) routeStatuses.value = status
  else if (status) query.status = status
  if (route.query.keyword) query.keyword = String(route.query.keyword)
  await fetch()
  if (route.query.shipmentId) {
    await openCreate(route.query.shipmentId)
  }
})
</script>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: var(--spacing-lg); }
.page-header h2 { margin: 0; }
.table-footer { display: flex; justify-content: flex-end; margin-top: var(--spacing-md); }
.muted { margin: 8px 0 0; font-size: 12px; color: var(--color-text-secondary); }
.return-box { width: 100%; }
.section-title { margin: 20px 0 10px; font-size: 13px; font-weight: 600; color: var(--color-text-secondary); }
.drawer-body { padding: 0 4px; }
.detail-actions { margin-top: 16px; display: flex; gap: 8px; flex-wrap: wrap; }
</style>