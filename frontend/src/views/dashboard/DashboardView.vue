<template>
  <div class="dashboard">
    <div class="welcome">
      <h2>工作台</h2>
      <p>{{ greeting }}</p>
    </div>

    <div class="stat-grid">
      <div class="stat-item">
        <span class="stat-value">{{ stats.purchaseOrderCount ?? '—' }}</span>
        <span class="stat-label">采购订单</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ stats.pendingInspectionCount ?? '—' }}</span>
        <span class="stat-label">待检批次</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ stats.workOrderInProgress ?? '—' }}</span>
        <span class="stat-label">生产中工单</span>
      </div>
      <div class="stat-item">
        <span class="stat-value">{{ finishedStock }}</span>
        <span class="stat-label">成品可用库存</span>
      </div>
    </div>
    <el-alert v-if="statsError" class="dashboard-alert" type="error" :closable="false" show-icon
              :title="statsError"/>

    <div class="todo-section">
      <h3>待办事项</h3>
      <el-alert v-if="todoError" type="error" :closable="false" show-icon :title="todoError"/>
      <div v-else-if="todoLoading" class="todo-loading">加载中…</div>
      <div v-else-if="todos.length" class="todo-grid">
        <div v-for="todo in todos" :key="todo.key" class="todo-card" @click="goTodo(todo)">
          <span class="todo-count">{{ todo.count }}</span>
          <span class="todo-title">{{ todo.title }}</span>
        </div>
      </div>
      <p v-else class="todo-empty">当前角色暂无待办</p>
    </div>

    <div class="quick-section">
      <h3>快捷入口</h3>
      <div v-if="quickLinks.length" class="quick-grid">
        <div class="quick-card" v-for="item in quickLinks" :key="item.path" @click="$router.push(item.path)">
          <el-icon :size="20"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </div>
      </div>
      <p v-else class="todo-empty">当前角色暂无可用快捷入口</p>
    </div>

    <div class="info-section">
      <div class="info-card">
        <h4>系统说明</h4>
        <p>本系统用于服装产品从原材料采购到销售售后的全生命周期追溯管理。各模块功能可通过左侧菜单进入，系统正在持续完善中。</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getOverview, getDashboardTodos } from '@/api/statistics'

const router = useRouter()
const userStore = useUserStore()
const stats = ref({})
const statsError = ref('')
const todos = ref([])
const todoLoading = ref(false)
const todoError = ref('')
const finishedStock = computed(() => {
  const value = Number(stats.value.finishedStock ?? 0)
  return Number.isFinite(value) ? value.toFixed(0) : '—'
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  const name = userStore.userInfo?.realName || userStore.userInfo?.username || ''
  const time = hour < 12 ? '上午好' : hour < 18 ? '下午好' : '晚上好'
  const roles = userStore.roles.join(' / ')
  return `${time}，${name}。当前角色：${roles}。`
})

async function loadStats() {
  try {
    const r = await getOverview()
    stats.value = r.data || {}
    statsError.value = ''
  } catch {
    stats.value = {}
    statsError.value = '工作台统计加载失败，请稍后重试'
  }
}

async function loadTodos() {
  todoLoading.value = true
  try {
    const r = await getDashboardTodos()
    todos.value = r.data || []
    todoError.value = ''
  } catch {
    todos.value = []
    todoError.value = '待办事项加载失败，请稍后重试'
  } finally {
    todoLoading.value = false
  }
}

function goTodo(todo) {
  router.push({ path: todo.path, query: todo.query || {} })
}

onMounted(() => {
  loadStats()
  loadTodos()
})

const allQuickLinks = [
  { path: '/basic/suppliers', label: '供应商管理', icon: 'OfficeBuilding', permission: 'basic:supplier' },
  { path: '/basic/materials', label: '原材料管理', icon: 'Goods', permission: 'basic:material' },
  { path: '/basic/products', label: '产品管理', icon: 'ShoppingBag', permission: 'basic:product' },
  { path: '/procurement/orders', label: '采购订单', icon: 'Document', permission: 'procurement:order' },
  { path: '/inspection/detect', label: '布料检测', icon: 'Picture', permission: 'inspection:detect' },
  { path: '/warehouse/inventory', label: '库存查询', icon: 'Box', permission: 'warehouse:inventory' },
]
const quickLinks = computed(() =>
  allQuickLinks.filter(item => userStore.hasPermission(item.permission)))
</script>

<style scoped>
.dashboard {
  max-width: 1000px;
}

/* 欢迎区 */
.welcome {
  margin-bottom: var(--spacing-lg);
}
.welcome h2 {
  margin: 0 0 8px;
  font-size: var(--font-size-2xl);
  font-weight: 600;
}
.welcome p {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

/* 统计网格 */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 1px;
  background: var(--color-border);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
  margin-bottom: var(--spacing-lg);
}

.stat-item {
  background: var(--color-surface);
  padding: 28px 24px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: var(--color-text);
  letter-spacing: -0.02em;
}

.stat-label {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  letter-spacing: 0.02em;
}

.dashboard-alert {
  margin-bottom: var(--spacing-lg);
}

/* 待办事项 */
.todo-section {
  margin-bottom: var(--spacing-lg);
}
.todo-section h3 {
  font-size: var(--font-size-base);
  font-weight: 600;
  margin: 0 0 12px;
  color: var(--color-text);
}
.todo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 12px;
}
.todo-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}
.todo-card:hover {
  background: var(--color-primary-light);
  border-color: var(--color-primary);
}
.todo-count {
  font-size: 24px;
  font-weight: 600;
  color: var(--color-primary);
  letter-spacing: -0.02em;
}
.todo-title {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}
.todo-empty,
.todo-loading {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

/* 快捷入口 */
.quick-section {
  margin-bottom: var(--spacing-lg);
}
.quick-section h3 {
  font-size: var(--font-size-base);
  font-weight: 600;
  margin: 0 0 12px;
  color: var(--color-text);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 1px;
  background: var(--color-border);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.quick-card {
  background: var(--color-surface);
  padding: 20px 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  transition: background 0.15s;
  color: var(--color-text-secondary);
}
.quick-card:hover {
  background: var(--color-primary-light);
  color: var(--color-primary);
}
.quick-card span {
  font-size: var(--font-size-xs);
}

/* 信息区 */
.info-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: 20px 24px;
}
.info-card h4 {
  margin: 0 0 8px;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}
.info-card p {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
}

/* === 响应式 === */
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .quick-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 560px) {
  .quick-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .stat-item {
    padding: 20px 16px;
  }
  .stat-value {
    font-size: 22px;
  }
  .quick-card {
    padding: 16px 12px;
  }
}
</style>