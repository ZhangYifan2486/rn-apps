import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      component: () => import('../layouts/AdminLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'dashboard',
          component: () => import('../views/DashboardView.vue'),
          meta: { title: '工作台' },
        },
        {
          path: 'situation',
          name: 'situation',
          component: () => import('../views/SituationView.vue'),
          meta: { title: '态势信息' },
        },
        {
          path: 'admins',
          name: 'admins',
          component: () => import('../views/AdminsView.vue'),
          meta: { title: '人员管理', listPage: true },
        },
        {
          path: 'staff',
          name: 'staff',
          component: () => import('../views/StaffsView.vue'),
          meta: { title: '职员管理', listPage: true },
        },
        {
          path: 'departments',
          name: 'departments',
          component: () => import('../views/DepartmentsView.vue'),
          meta: { title: '部门管理', listPage: true },
        },
        {
          path: 'datacenter-servers',
          name: 'datacenter-servers',
          component: () => import('../views/DatacenterServersView.vue'),
          meta: { title: '服务器管理', listPage: true },
        },
        {
          path: 'datacenter-sites',
          name: 'datacenter-sites',
          component: () => import('../views/DatacenterSitesView.vue'),
          meta: { title: '场地管理', listPage: true },
        },
        {
          path: 'visitors',
          name: 'visitors',
          component: () => import('../views/VisitorsView.vue'),
          meta: { title: '访客管理', listPage: true },
        },
        {
          path: 'visit-forms',
          name: 'visit-forms',
          component: () => import('../views/VisitFormsView.vue'),
          meta: { title: '申请单管理', listPage: true },
        },
        {
          path: 'roles',
          name: 'roles',
          component: () => import('../views/RolesView.vue'),
          meta: { title: '角色管理', listPage: true },
        },
        {
          path: 'menus',
          name: 'menus',
          component: () => import('../views/MenusView.vue'),
          meta: { title: '菜单管理', listPage: true },
        },
        {
          path: 'login-logs',
          name: 'login-logs',
          component: () => import('../views/LoginLogsView.vue'),
          meta: { title: '登录日志', listPage: true },
        },
        {
          path: 'property-assets',
          name: 'property-assets',
          component: () => import('../views/PropertyAssetsView.vue'),
          meta: { title: '资产管理', listPage: true },
        },
        {
          path: 'property-funds',
          name: 'property-funds',
          component: () => import('../views/PropertyFundsView.vue'),
          meta: { title: '资金管理', listPage: true },
        },
        {
          path: 'property-categories',
          name: 'property-categories',
          component: () => import('../views/PropertyCategoriesView.vue'),
          meta: { title: '分类管理', listPage: true },
        },
        {
          path: 'property-logs',
          name: 'property-logs',
          component: () => import('../views/PropertyLogsView.vue'),
          meta: { title: '财产流水', listPage: true },
        },
        {
          path: 'property-reservations',
          name: 'property-reservations',
          component: () => import('../views/PropertyReservationsView.vue'),
          meta: { title: '预定管理', listPage: true },
        },
        {
          path: 'property-subscriptions',
          name: 'property-subscriptions',
          component: () => import('../views/PropertySubscriptionsView.vue'),
          meta: { title: '订阅管理', listPage: true },
        },
        {
          path: 'dictionaries',
          name: 'dictionaries',
          component: () => import('../views/DictionariesView.vue'),
          meta: { title: '字典管理', listPage: true },
        },
        {
          path: 'nfc-devices',
          name: 'nfc-devices',
          component: () => import('../views/NfcDevicesView.vue'),
          meta: { title: 'NFC 管理', listPage: true },
        },
        {
          path: 'attendance-records',
          name: 'attendance-records',
          component: () => import('../views/AttendanceRecordsView.vue'),
          meta: { title: '考勤记录', listPage: true },
        },
        {
          path: 'employee-status',
          name: 'employee-status',
          component: () => import('../views/EmployeeStatusView.vue'),
          meta: { title: '员工状态', listPage: true },
        },
        {
          path: 'leave-records',
          name: 'leave-records',
          component: () => import('../views/LeaveRecordsView.vue'),
          meta: { title: '请假管理', listPage: true },
        },
        {
          path: 'overtime-records',
          name: 'overtime-records',
          component: () => import('../views/OvertimeRecordsView.vue'),
          meta: { title: '加班管理', listPage: true },
        },
        {
          path: 'trip-records',
          name: 'trip-records',
          component: () => import('../views/TripRecordsView.vue'),
          meta: { title: '出差管理', listPage: true },
        },
        {
          path: 'fieldwork-records',
          name: 'fieldwork-records',
          component: () => import('../views/FieldworkRecordsView.vue'),
          meta: { title: '外勤管理', listPage: true },
        },
        {
          path: 'reimbursement-records',
          name: 'reimbursement-records',
          component: () => import('../views/ReimbursementRecordsView.vue'),
          meta: { title: '报销管理', listPage: true },
        },
        {
          path: 'projects',
          name: 'projects',
          component: () => import('../views/ProjectsView.vue'),
          meta: { title: '项目管理', listPage: true },
        },
        {
          path: 'tasks',
          name: 'tasks',
          component: () => import('../views/TasksView.vue'),
          meta: { title: '事务管理', listPage: true },
        },
        {
          path: 'todos',
          name: 'todos',
          component: () => import('../views/TodosView.vue'),
          meta: { title: '待办管理', listPage: true },
        },
        {
          path: 'inventory',
          name: 'inventory',
          component: () => import('../views/InventoryView.vue'),
          meta: { title: '库存管理', listPage: true },
        },
        {
          path: 'products',
          name: 'products',
          component: () => import('../views/ProductsView.vue'),
          meta: { title: '商品管理', listPage: true },
        },
        {
          path: 'agent-config',
          name: 'agent-config',
          component: () => import('../views/AgentConfigView.vue'),
          meta: { title: 'AI 助手配置', listPage: true },
        },
        {
          path: 'no-menu-access',
          name: 'no-menu-access',
          component: () => import('../views/NoMenuAccessView.vue'),
          meta: { title: '未配置菜单' },
        },
        {
          path: ':pathMatch(.*)*',
          name: 'menu-placeholder',
          component: () => import('../views/MenuPlaceholderView.vue'),
          meta: { title: '菜单页面' },
        },
      ],
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
    },
  ],
})

router.beforeEach((to) => {
  const hasToken = Boolean(localStorage.getItem('admin_token'))
  if (to.meta.requiresAuth && !hasToken) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  const userType = localStorage.getItem('admin_user_type') || 'ADMIN'
  if (to.name === 'login' && hasToken) {
    if (userType === 'STAFF') {
      return firstStaffMenuPath() || { name: 'no-menu-access' }
    }
    return { name: 'dashboard' }
  }
  if (hasToken && userType === 'STAFF' && to.name !== 'no-menu-access') {
    const paths = staffMenuPaths()
    if (!paths.includes(to.path)) {
      return firstStaffMenuPath() || { name: 'no-menu-access' }
    }
  }
  return true
})

function readStaffMenus() {
  try {
    const menus = JSON.parse(localStorage.getItem('admin_menus') || '[]')
    return Array.isArray(menus) ? menus : []
  } catch {
    return []
  }
}

function staffMenuPaths(nodes = readStaffMenus()) {
  return nodes.flatMap((node) => [
    ...(node.path ? [node.path.startsWith('/') ? node.path : `/${node.path}`] : []),
    ...staffMenuPaths(node.children || []),
  ])
}

function firstStaffMenuPath(nodes = readStaffMenus()) {
  for (const node of nodes) {
    const childPath = firstStaffMenuPath(node.children || [])
    if (childPath) return childPath
    if (node.path) return node.path.startsWith('/') ? node.path : `/${node.path}`
  }
  return null
}

export default router
