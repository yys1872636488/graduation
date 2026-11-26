<template>
  <div class="page-container">
    <div class="page-header">
      <h2>生产工单</h2>
      <el-button type="primary" v-if="has('production:order:create')" @click="openCreate">手工建单</el-button>
    </div>

    <div class="search-card">
      <el-form :model="query" inline>
        <el-form-item><el-input v-model="query.keyword" placeholder="工单号" clearable style="width:180px" @keyup.enter="search"/></el-form-item>
        <el-form-item>
          <el-tag v-if="query.planId" closable @close="clearPlanFilter">生产计划筛选</el-tag>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </div>

    <el-tabs v-model="activeStatus" style="margin-top:12px" @tab-change="onStatusChange">
      <el-tab-pane label="全部" name=""/>
      <el-tab-pane label="待生产" name="PENDING"/>
      <el-tab-pane label="生产中" name="IN_PROGRESS"/>
      <el-tab-pane label="待质检" name="PENDING_QC"/>
      <el-tab-pane label="返工中" name="REWORKING"/>
      <el-tab-pane label="已完成" name="COMPLETED"/>
      <el-tab-pane label="已终止" name="TERMINATED"/>
    </el-tabs>

    <div class="table-card">
      <el-table :data="data" v-loading="loading" stripe>
        <el-table-column prop="workOrderNo" label="工单号" width="150"/>
        <el-table-column prop="productName" label="产品" min-width="120" show-overflow-tooltip/>
        <el-table-column prop="skuCode" label="SKU" width="155"/>
        <el-table-column prop="planNo" label="生产计划" width="135"><template #default="{row}">{{ row.planNo || '—' }}</template></el-table-column>
        <el-table-column prop="plannedQuantity" label="计划" width="65" align="right"/>
        <el-table-column label="合格" width="65" align="right"><template #default="{row}">{{ row.qualifiedQuantity }}</template></el-table-column>
        <el-table-column prop="manager" label="负责人" width="80" align="center"><template #default="{row}">{{ row.manager || '—' }}</template></el-table-column>
        <el-table-column label="当前阶段" width="90" align="center">
          <template #default="{row}">{{ stageLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{row}"><el-tag :type="statusMeta(row.status).type" size="small">{{ statusMeta(row.status).label }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="expectedEndDate" label="预计完成" width="105"><template #default="{row}">{{ row.expectedEndDate || '—' }}</template></el-table-column>
        <el-table-column label="实际完成" width="105">
          <template #default="{row}">
            <el-tooltip v-if="row.actualEndTime" :content="row.actualEndTime" placement="top">
              <span>{{ formatDate(row.actualEndTime) }}</span>
            </el-tooltip>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="155" fixed="right">
          <template #default="{row}">
            <div class="op-cell">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-if="primaryAction(row)" link :type="primaryAction(row).type"
                         @click="runAction(primaryAction(row).key, row)">{{ primaryAction(row).label }}</el-button>
              <el-dropdown v-if="moreActions(row).length" trigger="click" @command="cmd => runAction(cmd, row)">
                <el-button link type="primary">
                  更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-for="action in moreActions(row)" :key="action.key" :command="action.key"
                                      :class="{ 'danger-item': action.type === 'danger' }">{{ action.label }}</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-footer">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10,20,50]" layout="total, sizes, prev, pager, next" @change="fetch"/>
      </div>
    </div>

    <el-dialog v-model="formVisible" :title="editId ? '编辑生产工单' : '手工创建生产工单'" width="600px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="生产计划">
          <el-select v-model="form.planId" filterable clearable :disabled="!!editId" placeholder="可选，仅已下达计划可追加工单" style="width:100%" @change="onPlanChange">
            <el-option v-for="plan in plans" :key="plan.id"
                       :label="`${plan.planNo} · ${plan.productName} · 剩余 ${plan.remainingQuantity}`" :value="plan.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="产品" prop="productId">
          <el-select v-model="form.productId" filterable placeholder="请选择产品" style="width:100%" @change="form.skuId = null">
            <el-option v-for="p in products" :key="p.id" :label="`${p.productCode} ${p.name}`" :value="p.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="SKU" prop="skuId">
          <el-select v-model="form.skuId" filterable placeholder="请选择SKU" style="width:100%" :disabled="!form.productId">
            <el-option v-for="s in filteredSkus" :key="s.id" :label="`${s.skuCode} ${s.color || ''} ${s.sizeLabel || ''}`" :value="s.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="计划数量" prop="plannedQuantity">
          <el-input-number v-model="form.plannedQuantity" :min="1" :precision="0" style="width:180px"/>
        </el-form-item>
        <el-form-item label="负责人"><el-input v-model="form.manager" style="width:180px"/></el-form-item>
        <el-form-item label="开始日期"><el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width:180px"/></el-form-item>
        <el-form-item label="预计完成"><el-date-picker v-model="form.expectedEndDate" type="date" value-format="YYYY-MM-DD" style="width:180px"/></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2"/></el-form-item>
      </el-form>
      <template #footer><el-button @click="formVisible=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="cancelVisible" title="取消工单" width="420px">
      <p>确定取消工单「{{ cancelRow?.workOrderNo }}」？</p>
      <el-input v-model="cancelReason" type="textarea" :rows="2" placeholder="取消原因" maxlength="500"/>
      <template #footer>
        <el-button @click="cancelVisible=false">取消</el-button>
        <el-button type="danger" :loading="saving" @click="confirmCancel">确认取消</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="terminateVisible" title="终止工单" width="500px" :close-on-click-modal="false">
      <p>确定终止工单「{{ terminateRow?.workOrderNo }}」？</p>
      <el-form label-width="120px">
        <el-form-item label="实际完成数量">
          <el-input-number v-model="terminateForm.completedQuantity" :min="0"
                           :max="Number(terminateRow?.plannedQuantity || 0)" :precision="0" style="width:180px"/>
        </el-form-item>
        <el-form-item label="净领料数量">
          <span>{{ terminateDetail?.netIssuedQuantity ?? 0 }}</span>
        </el-form-item>
        <el-form-item label="终止原因">
          <el-input v-model="terminateForm.reason" type="textarea" :rows="2" maxlength="500" show-word-limit
                    placeholder="请填写终止原因（必填）"/>
        </el-form-item>
      </el-form>
      <p class="muted">终止后剩余计划数量作废，未使用领料将自动退回库存。</p>
      <template #footer>
        <el-button @click="terminateVisible=false">取消</el-button>
        <el-button type="danger" :loading="saving" @click="confirmTerminate">确认终止</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="生产工单详情" size="820px">
      <div v-if="detail">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="工单号">{{ detail.workOrderNo }}</el-descriptions-item>
          <el-descriptions-item label="生产计划">{{ detail.planNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态"><el-tag :type="statusMeta(detail.status).type" size="small">{{ statusMeta(detail.status).label }}</el-tag></el-descriptions-item>
          <el-descriptions-item label="产品">{{ detail.productName }}</el-descriptions-item>
          <el-descriptions-item label="SKU">{{ detail.skuCode }}</el-descriptions-item>
          <el-descriptions-item label="负责人">{{ detail.manager || '—' }}</el-descriptions-item>
          <el-descriptions-item label="计划数量">{{ detail.plannedQuantity }}</el-descriptions-item>
          <el-descriptions-item label="已完成">{{ detail.completedQuantity }}</el-descriptions-item>
          <el-descriptions-item label="合格数量">{{ detail.qualifiedQuantity }}</el-descriptions-item>
          <el-descriptions-item label="终止作废">{{ detail.terminatedQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="净领料">{{ detail.netIssuedQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="已检/待检">{{ detail.inspectedQuantity ?? 0 }} / {{ detail.uninspectedQuantity ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="领料状态">
            <el-tag :type="Number(detail.issueCount) > 0 ? 'success' : 'warning'" size="small">
              {{ Number(detail.issueCount) > 0 ? '已领料' : '未领料' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="实际开工">{{ detail.actualStartTime || '—' }}</el-descriptions-item>
          <el-descriptions-item label="预计完成">{{ detail.expectedEndDate || '—' }}</el-descriptions-item>
          <el-descriptions-item label="实际完成">{{ detail.actualEndTime || '—' }}</el-descriptions-item>
          <el-descriptions-item label="取消原因">{{ detail.cancelReason || '—' }}</el-descriptions-item>
          <el-descriptions-item label="终止原因">{{ detail.terminateReason || '—' }}</el-descriptions-item>
          <el-descriptions-item label="终止时间">{{ detail.terminatedAt || '—' }}</el-descriptions-item>
        </el-descriptions>
        <div class="detail-actions">
          <el-button v-if="firstBatchNo" @click="goBatchTrace">追溯成品批次</el-button>
          <el-button v-if="firstMaterialBatchNo" @click="goMaterialTrace">追溯原材料</el-button>
        </div>

        <el-tabs style="margin-top:16px">
          <el-tab-pane :label="`领料记录 (${detail.issues?.length || 0})`">
            <el-table :data="detail.issues || []" size="small" border>
              <el-table-column type="expand">
                <template #default="{ row }">
                  <div class="expand-box">
                    <el-table :data="row.items || []" size="small">
                      <el-table-column prop="batchNo" label="原材料批次" width="170"/>
                      <el-table-column prop="materialName" label="原材料" min-width="120"/>
                      <el-table-column prop="quantity" label="数量" width="90"/>
                      <el-table-column prop="unit" label="单位" width="70"/>
                    </el-table>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="issueNo" label="领料单号" width="170"/>
              <el-table-column prop="issueDate" label="领料日期" width="110"/>
              <el-table-column prop="issuer" label="领料人" width="100"/>
              <el-table-column prop="createdAt" label="登记时间" width="165"/>
            </el-table>
          </el-tab-pane>
          <el-tab-pane :label="`成品质检 (${detail.inspections?.length || 0})`">
            <el-table :data="detail.inspections || []" size="small" border>
              <el-table-column prop="inspectionNo" label="质检单号" width="170"/>
              <el-table-column label="类型" width="80">
                <template #default="{row}">
                  <el-tag :type="inspectionTypeMeta(row.inspectionType).type" size="small">
                    {{ inspectionTypeMeta(row.inspectionType).label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="inspectedQuantity" label="送检" width="80"/>
              <el-table-column prop="qualifiedQuantity" label="合格" width="80"/>
              <el-table-column prop="unqualifiedQuantity" label="不合格" width="80"/>
              <el-table-column prop="recheckQuantity" label="复检数量" width="90"/>
              <el-table-column prop="unresolvedQuantity" label="未结" width="80"/>
              <el-table-column label="结果" width="100"><template #default="{row}"><el-tag :type="resultMeta(row.result).type" size="small">{{ resultMeta(row.result).label }}</el-tag></template></el-table-column>
              <el-table-column prop="inspector" label="检验人" width="100"/>
            </el-table>
          </el-tab-pane>
          <el-tab-pane :label="`不合格处置 (${detail.dispositions?.length || 0})`">
            <el-table :data="detail.dispositions || []" size="small" border>
              <el-table-column prop="inspectionNo" label="质检单号" width="170"/>
              <el-table-column label="处理类型" width="90">
                <template #default="{row}">{{ dispositionTypeLabel(row.type) }}</template>
              </el-table-column>
              <el-table-column prop="quantity" label="数量" width="90" align="right"/>
              <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip/>
              <el-table-column prop="handler" label="处理人" width="100"/>
              <el-table-column prop="handledAt" label="处理时间" width="165"/>
            </el-table>
          </el-tab-pane>
          <el-tab-pane :label="`成品批次 (${detail.batches?.length || 0})`">
            <el-table :data="detail.batches || []" size="small" border>
              <el-table-column type="expand">
                <template #default="{ row }">
                  <div class="expand-box">
                    <el-table :data="row.materials || []" size="small">
                      <el-table-column prop="batchNo" label="原材料批次" width="170"/>
                      <el-table-column prop="materialName" label="原材料" min-width="120"/>
                      <el-table-column prop="quantity" label="使用数量" width="100"/>
                      <el-table-column prop="unit" label="单位" width="70"/>
                    </el-table>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="batchNo" label="成品批次号" width="170"/>
              <el-table-column prop="quantity" label="数量" width="90"/>
              <el-table-column prop="productionDate" label="生产日期" width="110"/>
              <el-table-column label="状态" width="100"><template #default="{row}"><el-tag :type="batchMeta(row.status).type" size="small">{{ batchMeta(row.status).label }}</el-tag></template></el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="状态轨迹">
            <el-table :data="statusLogs" size="small" border>
              <el-table-column prop="createdAt" label="时间" width="165"/>
              <el-table-column label="状态变化" min-width="190">
                <template #default="{row}">{{ row.fromStatus ? woLabel(row.fromStatus) + ' → ' : '' }}{{ woLabel(row.toStatus) }}</template>
              </el-table-column>
              <el-table-column prop="operatorName" label="操作人" width="100"/>
              <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip/>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import {
  WORK_ORDER_STATUS, FINISHED_INSPECTION_RESULT,
  FINISHED_BATCH_STATUS, PRODUCTION_PROCESSES,
  QUALITY_DISPOSITION_TYPES, INSPECTION_TYPES,
} from '@/utils/constants'
import {
  listWorkOrders, getWorkOrder, createWorkOrder, updateWorkOrder, startWorkOrder,
  cancelWorkOrder, terminateWorkOrder, getWorkOrderStatusLogs, listProductionPlans,
} from '@/api/production'
import { listProducts } from '@/api/product'
import { listSkus } from '@/api/sku'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const has = permission => userStore.hasPermission(permission)

const loading = ref(false), saving = ref(false)
const data = ref([]), total = ref(0)
const activeStatus = ref('')
const query = reactive({ page: 1, size: 10, keyword: '', status: '', planId: null })
const plans = ref([]), products = ref([]), skus = ref([])
const formVisible = ref(false), formRef = ref(null), editId = ref(null)
const detailVisible = ref(false), detail = ref(null), statusLogs = ref([])
const cancelVisible = ref(false), cancelRow = ref(null), cancelReason = ref('')
const terminateVisible = ref(false), terminateRow = ref(null), terminateDetail = ref(null)
const terminateForm = reactive({ completedQuantity: 0, reason: '' })
const form = reactive({ planId: null, productId: null, skuId: null, plannedQuantity: 100, manager: '', startDate: '', expectedEndDate: '', remark: '' })
const rules = {
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  skuId: [{ required: true, message: '请选择SKU', trigger: 'change' }],
  plannedQuantity: [{ required: true, message: '请输入计划数量', trigger: 'blur' }],
}
const filteredSkus = computed(() => skus.value.filter(s => !form.productId || s.productId === form.productId))
const firstBatchNo = computed(() => detail.value?.batches?.[0]?.batchNo || '')
const firstMaterialBatchNo = computed(() => (detail.value?.issues || [])
  .flatMap(issue => issue.items || [])
  .find(item => item.batchNo)?.batchNo || '')

function statusMeta(status) { return WORK_ORDER_STATUS[status] || { label: status || '未知', type: 'info' } }
function woLabel(status) { return WORK_ORDER_STATUS[status]?.label || status || '—' }
function resultMeta(result) { return FINISHED_INSPECTION_RESULT[result] || { label: result || '—', type: 'info' } }
function batchMeta(status) { return FINISHED_BATCH_STATUS[status] || { label: status || '未知', type: 'info' } }
function inspectionTypeMeta(type) { return INSPECTION_TYPES[type] || INSPECTION_TYPES.FIRST }
function dispositionTypeLabel(type) { return QUALITY_DISPOSITION_TYPES.find(item => item.value === type)?.label || type || '—' }
function processLabel(value) {
  return PRODUCTION_PROCESSES.find(item => item.value === value)?.label || value || '—'
}
function stageLabel(row) {
  switch (row.status) {
    case 'PENDING': return '未开工'
    case 'IN_PROGRESS': return row.currentProcess ? processLabel(row.currentProcess) : '生产中'
    case 'PENDING_QC': return '完工待检'
    case 'REWORKING': return '返工中'
    case 'COMPLETED': return '已完成'
    case 'CANCELLED': return '已取消'
    default: return processLabel(row.currentProcess)
  }
}
function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

async function fetch() {
  loading.value = true
  try {
    const r = await listWorkOrders({
      page: query.page, size: query.size,
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      planId: query.planId || undefined,
    })
    data.value = r.data.records; total.value = r.data.total
  } finally { loading.value = false }
}
function search() { query.page = 1; fetch() }
function resetQuery() {
  query.keyword = ''; query.status = ''; query.planId = null
  activeStatus.value = ''; query.page = 1; fetch()
}
function onStatusChange(name) { query.status = name; query.page = 1; fetch() }
function clearPlanFilter() { query.planId = null; query.page = 1; fetch() }

async function fetchOptions() {
  const [planRes, productRes, skuRes] = await Promise.all([
    listProductionPlans({ page: 1, size: 1000 }),
    listProducts({ page: 1, size: 1000, status: 1 }),
    listSkus({ page: 1, size: 1000, status: 1 }),
  ])
  plans.value = (planRes.data.records || []).filter(p =>
    ['RELEASED', 'IN_PROGRESS'].includes(p.status) && Number(p.remainingQuantity) > 0)
  products.value = productRes.data.records || []
  skus.value = skuRes.data.records || []
}
function resetForm() {
  editId.value = null
  form.planId = null; form.productId = null; form.skuId = null; form.plannedQuantity = 100
  form.manager = ''; form.startDate = ''; form.expectedEndDate = ''; form.remark = ''
  formRef.value?.clearValidate()
}
async function openCreate() { resetForm(); await fetchOptions(); formVisible.value = true }
async function openEdit(row) {
  await fetchOptions()
  editId.value = row.id
  form.planId = row.planId || null
  form.productId = row.productId
  form.skuId = row.skuId
  form.plannedQuantity = Number(row.plannedQuantity)
  form.manager = row.manager || ''
  form.startDate = row.startDate || ''
  form.expectedEndDate = row.expectedEndDate || ''
  form.remark = row.remark || ''
  formVisible.value = true
}
function onPlanChange(planId) {
  const plan = plans.value.find(p => p.id === planId)
  if (!plan) return
  form.productId = plan.productId
  form.skuId = plan.skuId
  form.plannedQuantity = Number(plan.remainingQuantity)
}
async function save() {
  if (!await formRef.value.validate().catch(() => false)) return
  saving.value = true
  try {
    const payload = {
      ...form,
      planId: form.planId || null,
      expectedEndDate: form.expectedEndDate || null,
      startDate: form.startDate || null,
    }
    if (editId.value) {
      await updateWorkOrder(editId.value, payload)
      ElMessage.success('工单已更新')
    } else {
      await createWorkOrder(payload)
      ElMessage.success('工单已创建，状态为待生产')
    }
    formVisible.value = false
    fetch()
  } finally { saving.value = false }
}
async function openDetail(row) {
  const [detailRes, logRes] = await Promise.all([
    getWorkOrder(row.id),
    getWorkOrderStatusLogs(row.id),
  ])
  detail.value = detailRes.data
  statusLogs.value = logRes.data || []
  detailVisible.value = true
}
async function start(row) {
  await startWorkOrder(row.id)
  ElMessage.success(row.status === 'REWORKING' ? '已开始返工' : '已开始生产')
  fetch()
}
// 操作列：当前状态的主操作平铺，其余收进“更多”
function rowActions(row) {
  const actions = []
  if (row.status === 'PENDING' && Number(row.issueCount) === 0 && has('production:issue-material')) {
    actions.push({ key: 'issue', label: '去领料', type: 'warning' })
  }
  if (row.status === 'PENDING' && Number(row.issueCount) === 0 && has('production:order:create')) {
    actions.push({ key: 'edit', label: '编辑', type: 'primary' })
  }
  if (['PENDING', 'REWORKING'].includes(row.status) && Number(row.issueCount) > 0 && has('production:order:start')) {
    actions.push({ key: 'start', label: row.status === 'REWORKING' ? '开始返工' : '开始生产', type: 'success' })
  }
  if (row.status === 'IN_PROGRESS' && has('production:order:report')) {
    actions.push({ key: 'report', label: '报工', type: 'warning' })
  }
  if (['PENDING_QC', 'REWORKING'].includes(row.status) && has('production:qc-write')) {
    actions.push({ key: 'qc', label: row.status === 'REWORKING' ? '去复检' : '去质检', type: 'primary' })
  }
  if (['PENDING', 'IN_PROGRESS', 'REWORKING'].includes(row.status)
      && Number(row.issueCount) > 0 && has('production:issue-material')) {
    actions.push({ key: 'issue', label: '追加领料', type: 'warning' })
  }
  if (row.status === 'PENDING' && has('production:order:cancel')) {
    actions.push({ key: 'cancel', label: '取消', type: 'danger' })
  }
  if (['IN_PROGRESS', 'PENDING_QC', 'REWORKING'].includes(row.status)
      && has('production:order:cancel')) {
    actions.push({ key: 'terminate', label: '终止', type: 'danger' })
  }
  return actions
}
function primaryAction(row) {
  return rowActions(row)[0] || null
}
function moreActions(row) {
  return rowActions(row).slice(1)
}
function runAction(key, row) {
  const handlers = {
    issue: goIssue,
    edit: openEdit,
    start,
    report: goProgress,
    qc: goQc,
    cancel: openCancel,
    terminate: openTerminate,
  }
  handlers[key]?.(row)
}

function goIssue(row) {
  router.push({ path: '/production/issues', query: { workOrderId: row.id } })
}
function goProgress(row) {
  router.push({ path: '/production/progress', query: { workOrderId: row.id } })
}
function goQc(row) {
  router.push({ path: '/production/qc', query: { workOrderId: row.id } })
}
function goBatchTrace() {
  if (firstBatchNo.value) {
    router.push({ path: '/traceability/reverse', query: { batchNo: firstBatchNo.value } })
  }
}
function goMaterialTrace() {
  if (firstMaterialBatchNo.value) {
    router.push({ path: '/traceability/forward', query: { batchNo: firstMaterialBatchNo.value } })
  }
}
function openCancel(row) {
  cancelRow.value = row
  cancelReason.value = ''
  cancelVisible.value = true
}
async function confirmCancel() {
  saving.value = true
  try {
    await cancelWorkOrder(cancelRow.value.id, { reason: cancelReason.value })
    ElMessage.success('工单已取消'); cancelVisible.value = false; fetch()
  } finally { saving.value = false }
}

async function openTerminate(row) {
  const r = await getWorkOrder(row.id)
  terminateRow.value = row
  terminateDetail.value = r.data
  terminateForm.completedQuantity = Number(row.completedQuantity || 0)
  terminateForm.reason = ''
  terminateVisible.value = true
}

async function confirmTerminate() {
  if (!terminateForm.reason?.trim()) {
    ElMessage.warning('请填写终止原因'); return
  }
  saving.value = true
  try {
    await terminateWorkOrder(terminateRow.value.id, {
      completedQuantity: terminateForm.completedQuantity,
      reason: terminateForm.reason.trim(),
    })
    ElMessage.success('工单已终止，未使用领料已自动退回')
    terminateVisible.value = false
    fetch()
  } finally { saving.value = false }
}

onMounted(async () => {
  if (route.query.planId) {
    query.planId = Number(route.query.planId)
  }
  if (route.query.status) {
    query.status = String(route.query.status)
  }
  if (route.query.keyword) {
    query.keyword = String(route.query.keyword)
  }
  await fetch()
})
</script>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: var(--spacing-lg); }
.page-header h2 { margin: 0; }
.table-footer { display: flex; justify-content: flex-end; margin-top: var(--spacing-md); }
.detail-actions { margin-top: 12px; display: flex; gap: 8px; flex-wrap: wrap; }
.expand-box { padding: 8px 24px; background: #fafbfc; }
</style>