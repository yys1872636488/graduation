<template>
  <div class="app-layout">
    <!-- 移动端遮罩 -->
    <div v-if="isMobile && mobileOpen" class="sidebar-mask" @click="mobileOpen = false"></div>

    <!-- 侧边栏 -->
    <aside class="sidebar" :class="{ collapsed: isCollapse && !isMobile, 'mobile-open': mobileOpen }">
      <div class="sidebar-brand">
        <div class="brand-icon">
          <svg width="28" height="28" viewBox="0 0 48 48" fill="none">
            <rect x="4" y="4" width="40" height="40" rx="4" stroke="rgba(255,255,255,0.6)" stroke-width="1.5"/>
            <path d="M16 18h4v12h-4zM22 14h4v16h-4zM28 18h4v12h-4z" fill="rgba(255,255,255,0.7)" opacity="0.6"/>
          </svg>
        </div>
        <transition name="fade">
          <span v-if="!isCollapse || isMobile" class="brand-text">服装追溯系统</span>
        </transition>
      </div>

      <nav class="sidebar-nav">
        <template v-for="menu in userStore.menus" :key="menu.id">
          <!-- 有子菜单 -->
          <div v-if="menu.children && menu.children.length" class="nav-group">
            <div class="nav-group-title" v-if="!isCollapse || isMobile">{{ menu.name }}</div>
            <template v-for="child in menu.children" :key="child.id">
              <router-link
                :to="child.path"
                class="nav-item"
                :class="{ active: isActive(child.path) }"
              >
                <span class="nav-icon" v-if="child.icon">
                  <el-icon :size="18"><component :is="child.icon" /></el-icon>
                </span>
                <span class="nav-label">{{ child.name }}</span>
              </router-link>
            </template>
          </div>
          <!-- 无子菜单的顶级菜单 -->
          <router-link
            v-else
            :to="menu.path"
            class="nav-item top-level"
            :class="{ active: isActive(menu.path) }"
          >
            <span class="nav-icon" v-if="menu.icon">
              <el-icon :size="18"><component :is="menu.icon" /></el-icon>
            </span>
            <span class="nav-label">{{ menu.name }}</span>
          </router-link>
        </template>
      </nav>

      <div class="sidebar-toggle" v-if="!isMobile" @click="isCollapse = !isCollapse">
        <el-icon :size="16"><Fold v-if="!isCollapse" /><Expand v-else /></el-icon>
      </div>
    </aside>

    <!-- 主区域 -->
    <div class="main-area">
      <!-- 顶部 -->
      <header class="topbar">
        <div class="topbar-left">
          <button v-if="isMobile" class="menu-btn" type="button" aria-label="打开菜单" @click="mobileOpen = true">
            <el-icon :size="18"><Menu /></el-icon>
          </button>
          <span class="page-title">{{ route.meta.title || '' }}</span>
        </div>
        <div class="topbar-right">
          <span class="user-name">{{ userStore.userInfo?.realName || userStore.userInfo?.username }}</span>
          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-avatar">
              {{ (userStore.userInfo?.realName || userStore.userInfo?.username || '?').charAt(0) }}
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <!-- 内容区 -->
      <main class="content">
        <router-view />
      </main>
    </div>

    <!-- 修改密码 -->
    <el-dialog v-model="pwdDialog" title="修改密码" width="420px" @closed="resetPwdForm">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="当前密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password
                    autocomplete="current-password" placeholder="请输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password
                    autocomplete="new-password" placeholder="6-128 位" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password
                    autocomplete="new-password" placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPwd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changePassword } from '@/api/auth'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isCollapse = ref(false)
const isMobile = ref(false)
const mobileOpen = ref(false)

// 响应式断点：<768px 抽屉式侧栏，<1200px 自动折叠为图标栏
const mobileQuery = window.matchMedia('(max-width: 767px)')
const compactQuery = window.matchMedia('(max-width: 1199px)')

function handleMobileChange(e) {
  isMobile.value = e.matches
  if (!e.matches) mobileOpen.value = false
}

function handleCompactChange(e) {
  isCollapse.value = e.matches
}

onMounted(() => {
  isMobile.value = mobileQuery.matches
  isCollapse.value = compactQuery.matches
  mobileQuery.addEventListener('change', handleMobileChange)
  compactQuery.addEventListener('change', handleCompactChange)
})

onBeforeUnmount(() => {
  mobileQuery.removeEventListener('change', handleMobileChange)
  compactQuery.removeEventListener('change', handleCompactChange)
})

// 移动端点击菜单跳转后自动收起抽屉
watch(() => route.path, () => {
  mobileOpen.value = false
})

const pwdDialog = ref(false)
const pwdSaving = ref(false)
const pwdFormRef = ref(null)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

function validateConfirm(rule, value, callback) {
  if (value !== pwdForm.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
  } else {
    callback()
  }
}

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 128, message: '新密码长度需为6-128位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
}

function resetPwdForm() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  pwdFormRef.value?.clearValidate()
}

async function submitPwd() {
  if (!await pwdFormRef.value.validate().catch(() => false)) return
  pwdSaving.value = true
  try {
    await changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword,
    })
    pwdDialog.value = false
    ElMessage.success('密码修改成功，请重新登录')
    setTimeout(() => userStore.logout(), 500)
  } catch {
    // 错误提示由 Axios 拦截器统一处理
  } finally {
    pwdSaving.value = false
  }
}

function isActive(path) {
  return route.path === path || route.path.startsWith(path + '/')
}

function handleCommand(cmd) {
  if (cmd === 'password') {
    pwdDialog.value = true
    return
  }
  if (cmd === 'logout') {
    ElMessageBox.confirm('确定退出当前账号？', '退出确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    }).then(() => {
      userStore.logout()
      router.push('/login')
    })
  }
}
</script>

<style scoped>
.app-layout {
  display: flex;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
}

/* 移动端抽屉遮罩 */
.sidebar-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 1000;
}

/* === 侧边栏 === */
.sidebar {
  width: 220px;
  min-width: 220px;
  background: var(--color-sidebar);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease, min-width 0.2s ease;
  position: relative;
  z-index: 10;
}
.sidebar.collapsed {
  width: 64px;
  min-width: 64px;
}

.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px;
  border-bottom: 1px solid rgba(255,255,255,0.06);
}
.brand-icon {
  flex-shrink: 0;
}
.brand-text {
  font-size: 15px;
  font-weight: 600;
  color: rgba(255,255,255,0.9);
  white-space: nowrap;
  overflow: hidden;
}

/* 导航 */
.sidebar-nav {
  flex: 1;
  overflow-y: auto;
  padding: 8px 0;
}
.sidebar-nav::-webkit-scrollbar { width: 0; }

.nav-group {
  margin-bottom: 4px;
}
.nav-group-title {
  padding: 12px 16px 4px;
  font-size: 11px;
  color: rgba(255,255,255,0.3);
  letter-spacing: 0.06em;
  white-space: nowrap;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  margin: 1px 8px;
  border-radius: var(--radius-md);
  color: rgba(255,255,255,0.55);
  text-decoration: none;
  font-size: 13px;
  transition: all 0.15s ease;
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
}
.nav-item:hover {
  color: rgba(255,255,255,0.85);
  background: var(--color-sidebar-hover);
}
.nav-item.active {
  color: #fff;
  background: var(--color-primary);
}
.nav-item.top-level {
  margin-top: 2px;
}

.nav-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  width: 18px;
  justify-content: center;
}
.nav-label {
  overflow: hidden;
  text-overflow: ellipsis;
}

.sidebar.collapsed .nav-group-title,
.sidebar.collapsed .nav-label,
.sidebar.collapsed .brand-text { display: none; }
.sidebar.collapsed .nav-item {
  justify-content: center;
  padding: 12px;
  margin: 2px 12px;
}

/* 折叠按钮 */
.sidebar-toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 14px;
  color: rgba(255,255,255,0.3);
  cursor: pointer;
  border-top: 1px solid rgba(255,255,255,0.06);
  transition: color 0.15s;
}
.sidebar-toggle:hover { color: rgba(255,255,255,0.6); }

/* === 主区域 === */
.main-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
}

/* 顶部栏 */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 52px;
  padding: 0 var(--spacing-lg);
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
  flex-shrink: 0;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

/* 移动端菜单按钮（仅 <768px 渲染） */
.menu-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: none;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  flex-shrink: 0;
}
.menu-btn:hover {
  background: var(--color-bg);
}

.page-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-name {
  font-size: 13px;
  color: var(--color-text-secondary);
}

.user-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.15s;
}
.user-avatar:hover { opacity: 0.85; }

/* 内容区 */
.content {
  flex: 1;
  overflow-y: auto;
  padding: var(--spacing-lg);
  background: var(--color-bg);
}

/* === 响应式 === */
@media (max-width: 1199px) and (min-width: 768px) {
  .content {
    padding: var(--spacing-md);
  }
}

@media (max-width: 767px) {
  /* 侧边栏改为抽屉，由顶部菜单按钮控制 */
  .sidebar {
    position: fixed;
    top: 0;
    left: 0;
    bottom: 0;
    width: 240px;
    min-width: 240px;
    transform: translateX(-100%);
    transition: transform 0.22s ease;
    z-index: 1001;
    box-shadow: 2px 0 16px rgba(0, 0, 0, 0.2);
  }
  .sidebar.mobile-open {
    transform: translateX(0);
  }
  .sidebar-toggle {
    display: none;
  }

  .topbar {
    height: 50px;
    padding: 0 var(--spacing-md);
  }
  .user-name {
    display: none;
  }
  .content {
    padding: var(--spacing-md);
  }
}

@media (max-width: 575px) {
  .content {
    padding: var(--spacing-sm) var(--spacing-md);
  }
}
</style>