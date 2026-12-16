<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ElButton } from 'element-plus'
import { menuApi, staffApi } from '../api'
import { useAuthStore } from '../stores/auth'
import NavigationTree from '../components/NavigationTree.vue'
import AgentMascot from '../components/AgentMascot.vue'

const SIDEBAR_STORAGE_KEY = 'admin_sidebar_collapsed'
const FAB_POS_KEY = 'admin_sidebar_fab_pos'
const FAB_SIZE = 44

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const menuError = ref('')
const signingOut = ref(false)

const collapsed = ref(readCollapsed())
const fabPos = ref(readFabPos())
const fabDragging = ref(false)
let fabDrag = null

const avatarInitial = computed(() => (auth.username || 'A').slice(0, 1).toUpperCase())
const isListPage = computed(() => Boolean(route.meta.listPage))
const isSituationPage = computed(() => route.name === 'situation')

function readCollapsed() {
  try {
    return localStorage.getItem(SIDEBAR_STORAGE_KEY) === '1'
  } catch {
    return false
  }
}

function clampFab(x, y) {
  if (typeof window === 'undefined') return { x, y }
  const maxX = Math.max(8, window.innerWidth - FAB_SIZE - 8)
  const maxY = Math.max(8, window.innerHeight - FAB_SIZE - 8)
  return {
    x: Math.min(Math.max(8, x), maxX),
    y: Math.min(Math.max(8, y), maxY),
  }
}

function readFabPos() {
  try {
    const saved = JSON.parse(localStorage.getItem(FAB_POS_KEY) || 'null')
    if (saved && Number.isFinite(saved.x) && Number.isFinite(saved.y)) {
      return clampFab(saved.x, saved.y)
    }
  } catch {
    // ignore invalid stored position
  }
  return clampFab(16, 16)
}

function saveFabPos() {
  try {
    localStorage.setItem(FAB_POS_KEY, JSON.stringify(fabPos.value))
  } catch {
    // ignore storage failure
  }
}

function collapseSidebar() {
  collapsed.value = true
  try {
    localStorage.setItem(SIDEBAR_STORAGE_KEY, '1')
  } catch {
    // ignore storage failure
  }
  fabPos.value = clampFab(fabPos.value.x, fabPos.value.y)
}

function expandSidebar() {
  collapsed.value = false
  try {
    localStorage.setItem(SIDEBAR_STORAGE_KEY, '0')
  } catch {
    // ignore storage failure
  }
}

function onFabPointerDown(event) {
  if (event.button > 0) return
  event.currentTarget?.setPointerCapture?.(event.pointerId)
  fabDrag = {
    pointerId: event.pointerId,
    startX: event.clientX,
    startY: event.clientY,
    originX: fabPos.value.x,
    originY: fabPos.value.y,
    moved: false,
  }
}

function onFabPointerMove(event) {
  if (!fabDrag || event.pointerId !== fabDrag.pointerId) return
  const dx = event.clientX - fabDrag.startX
  const dy = event.clientY - fabDrag.startY
  if (!fabDrag.moved && Math.hypot(dx, dy) < 5) return
  fabDrag.moved = true
  fabDragging.value = true
  fabPos.value = clampFab(fabDrag.originX + dx, fabDrag.originY + dy)
}

function onFabPointerUp(event) {
  if (!fabDrag || event.pointerId !== fabDrag.pointerId) return
  const wasDrag = fabDrag.moved
  fabDrag = null
  fabDragging.value = false
  if (wasDrag) {
    saveFabPos()
  } else {
    expandSidebar()
  }
}

function onFabPointerCancel() {
  fabDrag = null
  fabDragging.value = false
}

function onWindowResize() {
  fabPos.value = clampFab(fabPos.value.x, fabPos.value.y)
}

function onFabKeydown(event) {
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    expandSidebar()
  }
}

onMounted(async () => {
  window.addEventListener('resize', onWindowResize)
  auth.setMenus([])
  // 职员登录时补取角色信息（兼容老会话/登录响应未携带 role 的情况）
  if (auth.userType === 'STAFF') {
    auth.syncStaffProfile()
  }
  try {
    const menus = auth.userType === 'STAFF'
      ? await staffApi.navigation()
      : await menuApi.navigation()
    auth.setMenus(menus)
    if (auth.userType === 'STAFF' && route.name !== 'no-menu-access') {
      const paths = menuPaths(menus)
      if (!paths.includes(route.path)) {
        router.replace(firstMenuPath(menus) || { name: 'no-menu-access' })
      }
    }
  } catch (error) {
    menuError.value = error.message
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onWindowResize)
})

function menuPaths(nodes) {
  return nodes.flatMap((node) => [
    ...(node.path ? [node.path.startsWith('/') ? node.path : `/${node.path}`] : []),
    ...menuPaths(node.children || []),
  ])
}

function firstMenuPath(nodes) {
  for (const node of nodes) {
    const childPath = firstMenuPath(node.children || [])
    if (childPath) return childPath
    if (node.path) return node.path.startsWith('/') ? node.path : `/${node.path}`
  }
  return null
}

async function logout() {
  signingOut.value = true
  try {
    await auth.logout()
  } catch {
    auth.clearSession()
  } finally {
    signingOut.value = false
    router.replace({ name: 'login' })
  }
}
</script>

<template>
  <div
    class="admin-shell"
    :class="{ 'is-sidebar-collapsed': collapsed, 'is-situation-page': isSituationPage }"
  >
    <aside v-show="!collapsed" class="sidebar">
      <button
        class="sidebar-collapse-btn"
        type="button"
        title="收起菜单"
        aria-label="收起菜单"
        @click="collapseSidebar"
      >
        ‹
      </button>
      <RouterLink class="brand" :to="{ name: 'dashboard' }">
        <span class="brand-mark">Y</span>
        <span>
          <strong>Yifan Console</strong>
          <small>管理控制台</small>
        </span>
      </RouterLink>

      <div class="sidebar-nav">
        <div class="nav-caption">{{ auth.userType === 'STAFF' ? '工作空间' : '角色可见菜单' }}</div>
        <template v-if="auth.menus.length">
          <NavigationTree :nodes="auth.menus" />
        </template>
        <template v-else-if="!menuError">
          <p class="sidebar-hint">当前角色尚未配置菜单</p>
        </template>
        <p v-if="menuError" class="sidebar-hint">{{ menuError }}</p>
      </div>

      <div class="sidebar-account">
        <div class="account-row">
          <span class="avatar">{{ avatarInitial }}</span>
          <span class="account-info">
            <strong class="account-name">{{ auth.displayName || auth.username }}</strong>
            <small class="account-role">
              <span class="online-dot"></span>
              {{ auth.userType === 'STAFF' ? '职员账户已登录' : '管理账户已登录' }}
            </small>
          </span>
          <span class="environment-pill">{{ auth.userType }}</span>
        </div>
        <el-button class="sidebar-logout" :disabled="signingOut" @click="logout">
          {{ signingOut ? '退出中…' : '退出登录' }}
        </el-button>
      </div>
    </aside>

    <button
      v-if="collapsed"
      type="button"
      class="sidebar-fab"
      :class="{ 'is-dragging': fabDragging }"
      :style="{ left: `${fabPos.x}px`, top: `${fabPos.y}px` }"
      title="短按展开菜单，拖动可移动"
      aria-label="展开菜单"
      @pointerdown="onFabPointerDown"
      @pointermove="onFabPointerMove"
      @pointerup="onFabPointerUp"
      @pointercancel="onFabPointerCancel"
      @keydown="onFabKeydown"
      @dragstart.prevent
    >
      <span class="sidebar-fab-mark">Y</span>
    </button>

    <div class="workspace">
      <main
        class="page-content"
        :class="{ 'page-content--list': isListPage, 'page-content--situation': isSituationPage }"
      >
        <RouterView v-slot="{ Component }">
          <KeepAlive include="SituationView">
            <component :is="Component" />
          </KeepAlive>
        </RouterView>
      </main>
      <footer class="workspace-footer">Yifan Admin · 基础管理</footer>
    </div>

    <AgentMascot />
  </div>
</template>
