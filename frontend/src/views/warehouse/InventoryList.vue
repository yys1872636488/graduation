<template>
  <div class="page-container">
    <div class="page-header">
      <h2>库存查询</h2>
      <el-button v-if="has('inventory:adjust')" type="primary" :loading="reconciling" @click="openReconcile">库存对账</el-button>
    </div>

    <div class="search-card">
      <el-form :model="query" inline>
        <el-form-item label="仓库">
          <el-select v-model="query.warehouseId" placeholder="全部" clearable filterable style="width:160px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.name" :value="w.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.itemType" placeholder="全部" clearable style="width:120px">
            <el-option label="原材料" value="MATERIAL"/>
            <el-option label="成品" value="FINISHED"/>
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-input v-model="query.keyword" placeholder="批次号" clearable style="width:180px" @keyup.enter="search"/>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="resetQuery">重置</el-button></el-form-item>
      </el-form>
    </div>

    <div class="table-card" style="margin-top:16px">
      <el-table :data="data" v-loading="loading" stripe>
        <el-table-column prop="warehouseName" label="仓库" width="130"/>
        <el-table-column label="类型" width="90" align="center">
          <template #default="{row}">{{ itemTypeLabel(row.itemType) }}</template>
        </el-table-column>
        <el-table-column label="物料/成品" min-width="180" show-overflow-tooltip>
          <template #default="{row}">
            <template v-if="row.itemType === 'MATERIAL'">{{ row.materialCode }} {{ row.materialName }}</template>
            <template v-else>{{ row.productName }} / {{ row.skuCode }}</template>
          </template>
        </el-table-column>
        <el-table-column prop="batchNo" label="批次号" width="180"/>
        <el-table-column label="库存数量" width="110" align="right">
          <template #default="{row}">{{ row.quantity }} {{ row.unit }}</template>
        </el-table-column>
        <el-table-column label="可用数量" width="110" align="right">
          <template #default="{row}">{{ row.availableQuantity }} {{ row.unit }}</template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" width="165"/>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{row}">
            <el-button v-if="has('inventory:adjust')" link type="primary" @click="openAdjust(row)">调整</el-button>
            <el-button v-if="has('inventory:adjust')" link type="warning" @click="openTransfer(row)">移库</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-footer">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10,20,50]" layout="total, sizes, prev, pager, next" @change="fetch"/>
      </div>
    </div>
      <el-dialog v-model="adjustVisible" title="库存调整" width="480px" @closed="resetAdjust">
      <el-form label-width="110px">
        <el-form-item label="批次">{{ adjustRow?.batchNo }}</el-form-item>
        <el-form-item label="当前可用">{{ adjustRow?.availableQuantity }} {{ adjustRow?.unit }}</el-form-item>
        <el-form-item label="调整后可用" required>
          <el-input-number v-model="adjustQuantity" :min="0" :precision="2" :controls="false" style="width:180px"/>
        </el-form-item>
        <el-form-item label="调整原因" required>
          <el-input v-model="adjustReason" type="textarea" :rows="2" maxlength="200" show-word-limit
                    placeholder="请填写调整原因（必填）"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible=false">取消</el-button>
        <el-button type="primary" :loading="adjusting" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="transferVisible" title="库存移库" width="500px" @closed="resetTransfer">
      <el-form label-width="100px">
        <el-form-item label="批次">{{ transferRow?.batchNo }}</el-form-item>
        <el-form-item label="当前仓库">{{ transferRow?.warehouseName }}</el-form-item>
        <el-form-item label="当前可用">{{ transferRow?.availableQuantity }} {{ transferRow?.unit }}</el-form-item>
        <el-form-item label="目标仓库" required>
          <el-select v-model="transferWarehouseId" filterable placeholder="请选择目标仓库" style="width:100%">
            <el-option v-for="w in warehouses.filter(item => item.id !== transferRow?.warehouseId)"
                       :key="w.id" :label="w.name" :value="w.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="移库原因" required>
          <el-input v-model="transferReason" type="textarea" :rows="2" maxlength="200"
                    show-word-limit placeholder="请填写移库原因（必填）"/>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible=false">取消</el-button>
        <el-button type="primary" :loading="transferring" @click="submitTransfer">确认移库</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="reconcileVisible" title="库存对账结果" width="800px">
      <template v-if="reconcileResult">
        <p class="muted">
          原材料检查 {{ reconcileResult.materialChecked }} 个，修正 {{ reconcileResult.materialFixed }} 个；
          成品检查 {{ reconcileResult.finishedChecked }} 个，修正 {{ reconcileResult.finishedFixed }} 个。
        </p>
        <el-table v-if="reconcileResult.fixes?.length" :data="reconcileResult.fixes" size="small" border max-height="380">
          <el-table-column label="类型" width="80" align="center">
            <template #default="{row}">{{ row.itemType === 'MATERIAL' ? '原材料' : '成品' }}</template>
          </el-table-column>
          <el-table-column prop="batchNo" label="批次号" width="170"/>
          <el-table-column prop="beforeAvailable" label="调整前可用" width="100" align="right"/>
          <el-table-column prop="afterAvailable" label="调整后可用" width="100" align="right"/>
          <el-table-column label="状态变化" min-width="170">
            <template #default="{row}">{{ row.beforeStatus }} → {{ row.afterStatus }}</template>
          </el-table-column>
          <el-table-column prop="action" label="说明" min-width="160"/>
        </el-table>
        <el-empty v-else description="库存余额与批次缓存一致，无需修正" :image-size="60"/>
      </template>
      <template #footer><el-button @click="reconcileVisible=false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { listInventory, adjustInventory, reconcileInventory, transferInventory } from '@/api/inventory'
import { listWarehouses } from '@/api/warehouse'

const userStore = useUserStore()
const has = permission => userStore.hasPermission(permission)
const adjustVisible = ref(false), adjustRow = ref(null), adjustQuantity = ref(0), adjustReason = ref(''), adjusting = ref(false)
const reconcileVisible = ref(false), reconcileResult = ref(null), reconciling = ref(false)
const transferVisible = ref(false), transferRow = ref(null), transferWarehouseId = ref(null), transferReason = ref(''), transferring = ref(false)

const loading = ref(false)
const data = ref([]), total = ref(0), warehouses = ref([])
const query = reactive({ page: 1, size: 10, warehouseId: null, itemType: '', keyword: '' })

function itemTypeLabel(type) { return type === 'FINISHED' ? '成品' : '原材料' }

async function fetch() {
  loading.value = true
  try {
    const r = await listInventory({
      page: query.page, size: query.size,
      warehouseId: query.warehouseId || undefined,
      itemType: query.itemType || undefined,
      keyword: query.keyword || undefined,
    })
    data.value = r.data.records; total.value = r.data.total
  } finally { loading.value = false }
}
function search() { query.page = 1; fetch() }

function openAdjust(row) {
  adjustRow.value = row
  adjustQuantity.value = Number(row.availableQuantity)
  adjustReason.value = ''
  adjustVisible.value = true
}
function resetAdjust() { adjustRow.value = null; adjustReason.value = '' }
async function submitAdjust() {
  if (adjustQuantity.value == null || Number(adjustQuantity.value) < 0) {
    ElMessage.warning('请输入调整后可用数量'); return
  }
  if (Number(adjustQuantity.value) === Number(adjustRow.value.availableQuantity)) {
    ElMessage.warning('调整数量与当前可用数量相同'); return
  }
  if (!adjustReason.value.trim()) { ElMessage.warning('请填写调整原因'); return }
  adjusting.value = true
  try {
    await adjustInventory({
      itemType: adjustRow.value.itemType,
      batchId: adjustRow.value.batchId,
      targetQuantity: adjustQuantity.value,
      reason: adjustReason.value.trim(),
    })
    ElMessage.success('库存已调整')
    adjustVisible.value = false
    fetch()
  } finally { adjusting.value = false }
}
function openTransfer(row) {
  transferRow.value = row
  transferWarehouseId.value = null
  transferReason.value = ''
  transferVisible.value = true
}
function resetTransfer() { transferRow.value = null; transferWarehouseId.value = null; transferReason.value = '' }
async function submitTransfer() {
  if (!transferWarehouseId.value) { ElMessage.warning('请选择目标仓库'); return }
  if (!transferReason.value.trim()) { ElMessage.warning('请填写移库原因'); return }
  transferring.value = true
  try {
    await transferInventory({
      itemType: transferRow.value.itemType,
      batchId: transferRow.value.batchId,
      fromWarehouseId: transferRow.value.warehouseId,
      toWarehouseId: transferWarehouseId.value,
      reason: transferReason.value.trim(),
    })
    ElMessage.success('移库成功')
    transferVisible.value = false
    fetch()
  } finally { transferring.value = false }
}
async function openReconcile() {
  reconciling.value = true
  try {
    const r = await reconcileInventory()
    reconcileResult.value = r.data
    reconcileVisible.value = true
    ElMessage.success('库存对账完成')
    fetch()
  } finally { reconciling.value = false }
}
function resetQuery() { query.warehouseId = null; query.itemType = ''; query.keyword = ''; query.page = 1; fetch() }

async function loadWarehouses() {
  const r = await listWarehouses({ page: 1, size: 1000, status: 1 })
  warehouses.value = r.data.records || []
}

onMounted(() => { loadWarehouses(); fetch() })
</script>

<style scoped>
.table-footer { display: flex; justify-content: flex-end; margin-top: var(--spacing-md); }
</style>