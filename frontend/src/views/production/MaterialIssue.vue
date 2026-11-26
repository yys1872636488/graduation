<template>
  <div class="page-container">
    <div class="page-header">
      <h2>领料管理</h2>
      <el-button type="primary" v-if="has('production:issue-material')" @click="openCreate()">登记领料</el-button>
    </div>

    <div class="search-card">
      <el-form :model="query" inline>
        <el-form-item><el-input v-model="query.keyword" placeholder="领料单号" clearable style="width:200px" @keyup.enter="search"/></el-form-item>
        <el-form-item v-if="query.workOrderId">
          <el-tag closable @close="clearWorkOrderFilter">仅看当前工单</el-tag>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </div>

    <div class="table-card" style="margin-top:16px">
      <el-table :data="data" v-loading="loading" stripe>
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand-box">
              <el-table :data="row.items || []" size="small">
                <el-table-column prop="batchNo" label="原材料批次" width="180"/>
                <el-table-column label="原材料" min-width="150">
                  <template #default="{ row: item }">{{ item.materialCode }} {{ item.materialName }}</template>
                </el-table-column>
                <el-table-column prop="quantity" label="领料数量" width="110"/>
                <el-table-column label="已退数量" width="100" align="right"><template #default="{ row: item }">{{ item.returnedQuantity || 0 }}</template></el-table-column>
                <el-table-column prop="unit" label="单位" width="80"/>
                <el-table-column prop="remark" label="备注" min-width="120"/>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="issueNo" label="领料单号" min-width="170"/>
        <el-table-column prop="workOrderNo" label="生产工单" min-width="180"/>
        <el-table-column prop="issueDate" label="领料日期" min-width="100" align="center"/>
        <el-table-column prop="issuer" label="领料人" min-width="100" align="center"/>
        <el-table-column label="明细数" min-width="70" align="center"><template #default="{row}">{{ row.items?.length || 0 }}</template></el-table-column>
        <el-table-column label="退料状态" min-width="90" align="center">
          <template #default="{row}">
            <el-tag :type="issueStatusMeta(row.status).type" size="small">{{ issueStatusMeta(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="登记时间" min-width="160"/>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{row}">
            <el-button v-if="canReturn(row) && has('production:issue-material')"
                       link type="primary" @click="openReturn(row)">退料</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-footer">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10,20,50]" layout="total, sizes, prev, pager, next" @change="fetch"/>
      </div>
    </div>

    <el-dialog v-model="formVisible" title="登记领料" width="760px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="生产工单" prop="workOrderId">
              <el-select v-model="form.workOrderId" filterable placeholder="选择待执行/生产中工单" style="width:100%">
                <el-option v-for="order in orders" :key="order.id" :label="`${order.workOrderNo} · ${order.productName} · ${order.skuCode}`" :value="order.id"/>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="领料日期" prop="issueDate">
              <el-date-picker v-model="form.issueDate" type="date" value-format="YYYY-MM-DD" style="width:100%"/>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="领料人" prop="issuer"><el-input v-model="form.issuer" maxlength="50" placeholder="默认当前登录人，可修改" style="width:200px"/></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2"/></el-form-item>
        <el-form-item label="领料明细">
          <el-table :data="form.items" size="small" border>
            <el-table-column label="原材料批次" min-width="260">
              <template #default="{ row }">
                <el-select v-model="row.materialBatchId" filterable placeholder="选择已入库批次" style="width:100%" @change="onBatchChange(row)">
                  <el-option v-for="batch in batches" :key="batch.id"
                             :label="`${batch.batchNo} · ${batch.materialName} · ${batch.quantity}${batch.unit}`" :value="batch.id"/>
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="130">
              <template #default="{ row }"><el-input-number v-model="row.quantity" :min="0.01" :precision="2" :controls="false" style="width:100%"/></template>
            </el-table-column>
            <el-table-column label="单位" width="80"><template #default="{ row }"><el-input v-model="row.unit" disabled/></template></el-table-column>
            <el-table-column label="备注" width="150"><template #default="{ row }"><el-input v-model="row.remark"/></template></el-table-column>
            <el-table-column width="60"><template #default="{ $index }"><el-button link type="danger" @click="removeItem($index)">删除</el-button></template></el-table-column>
          </el-table>
          <el-button class="add-item" @click="addItem">+ 添加明细</el-button>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="formVisible=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">确认领料</el-button></template>
    </el-dialog>

    <el-dialog v-model="returnVisible" title="生产退料" width="820px" @closed="resetReturn">
      <p class="muted">领料单：{{ returnIssueNo }}</p>
      <el-table :data="returnItems" size="small" border>
        <el-table-column prop="batchNo" label="原材料批次" width="170"/>
        <el-table-column label="原材料" min-width="150" show-overflow-tooltip>
          <template #default="{row}">{{ row.materialCode }} {{ row.materialName }}</template>
        </el-table-column>
        <el-table-column label="领料数量" width="100" align="right">
          <template #default="{row}">{{ row.quantity }} {{ row.unit }}</template>
        </el-table-column>
        <el-table-column label="已退" width="90" align="right">
          <template #default="{row}">{{ row.returnedQuantity || 0 }}</template>
        </el-table-column>
        <el-table-column label="可退" width="90" align="right">
          <template #default="{row}">{{ returnable(row) }}</template>
        </el-table-column>
        <el-table-column label="本次退料" width="140">
          <template #default="{row}">
            <el-input-number v-model="row.returnQuantity" :min="0" :max="returnable(row)"
                             :precision="2" :controls="false" style="width:100%"/>
          </template>
        </el-table-column>
      </el-table>
      <el-form label-width="90px" style="margin-top:16px">
        <el-form-item label="退料原因" required>
          <el-input v-model="returnReason" type="textarea" :rows="2" maxlength="200" show-word-limit
                    placeholder="请填写退料原因（必填）"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible=false">取消</el-button>
        <el-button type="primary" :loading="returning" @click="submitReturn">确认退料</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { MATERIAL_ISSUE_STATUS } from '@/utils/constants'
import { listMaterialIssues, createMaterialIssue, returnMaterialIssue, listWorkOrders } from '@/api/production'
import { listMaterialBatches } from '@/api/batch'

const route = useRoute()
const userStore = useUserStore()
const has = permission => userStore.hasPermission(permission)
const operatorName = () => userStore.userInfo?.realName || userStore.userInfo?.username || ''

const loading = ref(false), saving = ref(false)
const data = ref([]), total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '', workOrderId: null })
const orders = ref([]), batches = ref([])
const formVisible = ref(false), formRef = ref(null)
const returnVisible = ref(false), returnItems = ref([]), returnIssueId = ref(null)
const returnIssueNo = ref(''), returnReason = ref(''), returning = ref(false)

function issueStatusMeta(status) {
  return MATERIAL_ISSUE_STATUS[status] || { label: status || '—', type: 'info' }
}
function returnable(row) {
  return Math.max(0, Number(row.quantity || 0) - Number(row.returnedQuantity || 0))
}
function canReturn(row) {
  return row.status !== 'RETURNED' && !['COMPLETED', 'TERMINATED'].includes(row.workOrderStatus)
}
function openReturn(row) {
  returnIssueId.value = row.id
  returnIssueNo.value = row.issueNo
  returnItems.value = (row.items || [])
    .filter(item => returnable(item) > 0)
    .map(item => ({ ...item, returnQuantity: 0 }))
  returnReason.value = ''
  returnVisible.value = true
}
function resetReturn() {
  returnItems.value = []
  returnReason.value = ''
}
async function submitReturn() {
  const items = returnItems.value.filter(item => Number(item.returnQuantity) > 0)
  if (!items.length) { ElMessage.warning('请填写本次退料数量'); return }
  if (items.some(item => Number(item.returnQuantity) > returnable(item))) {
    ElMessage.warning('退料数量不能超过可退数量'); return
  }
  if (!returnReason.value.trim()) { ElMessage.warning('请填写退料原因'); return }
  returning.value = true
  try {
    await returnMaterialIssue(returnIssueId.value, {
      items: items.map(item => ({ issueItemId: item.id, quantity: item.returnQuantity })),
      reason: returnReason.value.trim(),
    })
    ElMessage.success('退料成功，库存已回补')
    returnVisible.value = false
    fetch()
  } finally { returning.value = false }
}
const form = reactive({ workOrderId: null, issueDate: '', issuer: '', remark: '', items: [] })
const rules = {
  workOrderId: [{ required: true, message: '请选择生产工单', trigger: 'change' }],
  issueDate: [{ required: true, message: '请选择领料日期', trigger: 'change' }],
  issuer: [
    { required: true, message: '请填写领料人', trigger: 'blur' },
    { max: 50, message: '领料人不能超过50个字符', trigger: 'blur' },
  ],
}

function today() {
  const d = new Date(); const p = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

async function fetch() {
  loading.value = true
  try {
    const r = await listMaterialIssues({
      page: query.page, size: query.size,
      keyword: query.keyword || undefined,
      workOrderId: query.workOrderId || undefined,
    })
    data.value = r.data.records; total.value = r.data.total
  } finally { loading.value = false }
}
function search() { query.page = 1; fetch() }
function resetQuery() { query.keyword = ''; query.workOrderId = null; query.page = 1; fetch() }
function clearWorkOrderFilter() { query.workOrderId = null; query.page = 1; fetch() }

async function openCreate(presetWorkOrderId = null) {
  const [orderRes, batchRes] = await Promise.all([
    listWorkOrders({ page: 1, size: 1000 }),
    listMaterialBatches({ page: 1, size: 1000, inspectionStatus: 'STOCKED' }),
  ])
  orders.value = (orderRes.data.records || []).filter(o =>
    ['PENDING', 'IN_PROGRESS', 'REWORKING'].includes(o.status))
  batches.value = batchRes.data.records || []
  form.workOrderId = presetWorkOrderId && orders.value.some(o => o.id === presetWorkOrderId)
    ? presetWorkOrderId : null
  form.issueDate = today()
  form.issuer = operatorName()
  addItem()
  formVisible.value = true
}
function resetForm() {
  form.workOrderId = null; form.issueDate = ''; form.issuer = ''; form.remark = ''; form.items = []
  formRef.value?.clearValidate()
}
function addItem() { form.items.push({ materialBatchId: null, quantity: 1, unit: '', remark: '' }) }
function removeItem(index) { form.items.splice(index, 1) }
function onBatchChange(row) {
  const batch = batches.value.find(item => item.id === row.materialBatchId)
  row.unit = batch?.unit || ''
}
async function save() {
  if (!await formRef.value.validate().catch(() => false)) return
  if (!form.items.length) { ElMessage.warning('请至少添加一条领料明细'); return }
  if (form.items.some(item => !item.materialBatchId || !item.quantity || Number(item.quantity) <= 0)) {
    ElMessage.warning('请完善每条领料明细'); return
  }
  saving.value = true
  try {
    await createMaterialIssue(form.workOrderId, {
      issueDate: form.issueDate,
      issuer: form.issuer,
      remark: form.remark,
      items: form.items.map(item => ({ materialBatchId: item.materialBatchId, quantity: item.quantity, remark: item.remark })),
    })
    ElMessage.success('领料登记成功'); formVisible.value = false; fetch()
  } finally { saving.value = false }
}
onMounted(async () => {
  if (route.query.workOrderId) {
    query.workOrderId = Number(route.query.workOrderId)
  }
  await fetch()
  if (query.workOrderId) {
    await openCreate(query.workOrderId)
    if (!orders.value.some(o => o.id === query.workOrderId)) {
      ElMessage.warning('未找到可领料的生产工单，可能状态已变化')
    }
  }
})
</script>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: var(--spacing-lg); }
.page-header h2 { margin: 0; }
.table-footer { display: flex; justify-content: flex-end; margin-top: var(--spacing-md); }
.expand-box { padding: 8px 24px; background: #fafbfc; }
.add-item { margin-top: 10px; }
</style>