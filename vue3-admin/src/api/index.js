import http from './http'

export const authApi = {
  login: (payload) => http.post('/api/admin/login', payload),
  logout: () => http.post('/api/admin/logout'),
}

export const adminApi = {
  page: (params) => http.get('/api/admin/page', { params }),
  create: (payload) => http.post('/api/admin', payload),
  update: (id, payload) => http.put(`/api/admin/${id}`, payload),
  delete: (id) => http.delete(`/api/admin/${id}`),
}

export const loginLogApi = {
  page: (params) => http.get('/api/login-log/page', { params }),
}

export const staffApi = {
  login: (payload) => http.post('/api/staff/login', payload),
  logout: () => http.post('/api/staff/logout'),
  me: () => http.get('/api/staff/me'),
  navigation: () => http.get('/api/staff/navigation'),
  page: (params) => http.get('/api/staff/page', { params }),
  get: (id) => http.get(`/api/staff/${id}`),
  create: (payload) => http.post('/api/staff', payload),
  update: (id, payload) => http.put(`/api/staff/${id}`, payload),
  delete: (id) => http.delete(`/api/staff/${id}`),
  setPassword: (id, payload) => http.post(`/api/staff/${id}/password`, payload),
}

export const projectTaskApi = {
  projects: () => http.get('/api/projects'),
  currentProject: () => http.get('/api/projects/current'),
  updateCurrentProject: (projectId) => http.put('/api/projects/current', { projectId }),
  createProject: (payload) => http.post('/api/projects', payload),
  updateProjectStatus: (id, status) => http.put(`/api/projects/${id}/status`, { status }),
  deleteProject: (id) => http.delete(`/api/projects/${id}`),
  staffOptions: () => http.get('/api/projects/staff-options'),
  tasks: (projectId) => http.get(`/api/projects/${projectId}/tasks`),
  taskTree: (id) => http.get(`/api/tasks/${id}/tree`),
  createTask: (payload) => http.post('/api/tasks', payload),
  updateTask: (id, payload) => http.put(`/api/tasks/${id}`, payload),
  updateTaskStatus: (id, status) => http.put(`/api/tasks/${id}/status`, { status }),
}

export const departmentApi = {
  list: () => http.get('/api/department'),
  get: (id) => http.get(`/api/department/${id}`),
  create: (payload) => http.post('/api/department', payload),
  update: (id, payload) => http.put(`/api/department/${id}`, payload),
  delete: (id) => http.delete(`/api/department/${id}`),
}

export const datacenterApi = {
  sites: () => http.get('/api/datacenter/sites'),
  createSite: (payload) => http.post('/api/datacenter/sites', payload),
  updateSite: (id, payload) => http.put(`/api/datacenter/sites/${id}`, payload),
  deleteSite: (id) => http.delete(`/api/datacenter/sites/${id}`),
  servers: () => http.get('/api/datacenter/servers'),
  createServer: (payload) => http.post('/api/datacenter/servers', payload),
  updateServer: (id, payload) => http.put(`/api/datacenter/servers/${id}`, payload),
  deleteServer: (id) => http.delete(`/api/datacenter/servers/${id}`),
  createService: (serverId, payload) => http.post(`/api/datacenter/servers/${serverId}/services`, payload),
  updateService: (serverId, serviceId, payload) => (
    http.put(`/api/datacenter/servers/${serverId}/services/${serviceId}`, payload)
  ),
  deleteService: (serverId, serviceId) => (
    http.delete(`/api/datacenter/servers/${serverId}/services/${serviceId}`)
  ),
}

export const visitFormApi = {
  page: (params) => http.get('/api/visit-form/page', { params }),
  get: (id) => http.get(`/api/visit-form/${id}`),
  audit: (id, status) => http.post(`/api/visit-form/${id}/audit`, { status }),
}

export const visitorApi = {
  page: (params) => http.get('/api/visitor/page', { params }),
  get: (id) => http.get(`/api/visitor/${id}`),
  update: (id, payload) => http.put(`/api/visitor/${id}`, payload),
  clearCar: (id) => http.delete(`/api/visitor/${id}/car`),
}

export const roleApi = {
  page: (params) => http.get('/api/role/page', { params }),
  create: (payload) => http.post('/api/role', payload),
  update: (id, payload) => http.put(`/api/role/${id}`, payload),
  delete: (id) => http.delete(`/api/role/${id}`),
  menuTree: (id) => http.get(`/api/role/${id}/menu-tree`),
  updateMenus: (id, menuIds) => http.put(`/api/role/${id}/menus`, { menuIds }),
}

export const menuApi = {
  tree: () => http.get('/api/menu/tree'),
  navigation: () => http.get('/api/menu/navigation'),
  create: (payload) => http.post('/api/menu', payload),
  update: (id, payload) => http.put(`/api/menu/${id}`, payload),
  delete: (id) => http.delete(`/api/menu/${id}`),
}

export const nfcDeviceApi = {
  page: (params) => http.get('/api/nfc-device/page', { params }),
  get: (id) => http.get(`/api/nfc-device/${id}`),
  create: (payload) => http.post('/api/nfc-device', payload),
  update: (id, payload) => http.put(`/api/nfc-device/${id}`, payload),
  delete: (id) => http.delete(`/api/nfc-device/${id}`),
  issueToStaff: (payload) => http.post('/api/nfc-device/issue-to-staff', payload),
  issueToVisitor: (payload) => http.post('/api/nfc-device/issue-to-visitor', payload),
  recycle: (id) => http.post(`/api/nfc-device/${id}/recycle`),
  disable: (id) => http.post(`/api/nfc-device/${id}/disable`),
  myDevices: (params) => http.get('/api/nfc-device/my', { params }),
}

export const dictApi = {
  page: (params) => http.get('/api/dict/page', { params }),
  get: (id) => http.get(`/api/dict/${id}`),
  create: (payload) => http.post('/api/dict', payload),
  update: (id, payload) => http.put(`/api/dict/${id}`, payload),
  delete: (id) => http.delete(`/api/dict/${id}`),
}

export const employeeApi = {
  attendanceAddress: (id, punch, signal) => http.get(`/api/employee/attendance/${id}/address`, { params: { punch }, signal }),
  attendancePage: (params) => http.get('/api/employee/attendance/page', { params }),
  createAttendance: (payload) => http.post('/api/employee/attendance', payload),
  updateAttendance: (id, payload) => http.put(`/api/employee/attendance/${id}`, payload),
  auditAttendance: (id, status) => http.post(`/api/employee/attendance/${id}/audit`, { status }),
  deleteAttendance: (id) => http.delete(`/api/employee/attendance/${id}`),
  statusPage: (params) => http.get('/api/employee/status/page', { params }),
  leavePage: (params) => http.get('/api/employee/leaves/page', { params }),
  createLeave: (payload) => http.post('/api/employee/leaves', payload),
  updateLeave: (id, payload) => http.put(`/api/employee/leaves/${id}`, payload),
  auditLeave: (id, status) => http.post(`/api/employee/leaves/${id}/audit`, { status }),
  deleteLeave: (id) => http.delete(`/api/employee/leaves/${id}`),
  overtimePage: (params) => http.get('/api/employee/overtimes/page', { params }),
  createOvertime: (payload) => http.post('/api/employee/overtimes', payload),
  updateOvertime: (id, payload) => http.put(`/api/employee/overtimes/${id}`, payload),
  deleteOvertime: (id) => http.delete(`/api/employee/overtimes/${id}`),
  tripPage: (params) => http.get('/api/employee/trips/page', { params }),
  createTrip: (payload) => http.post('/api/employee/trips', payload),
  updateTrip: (id, payload) => http.put(`/api/employee/trips/${id}`, payload),
  deleteTrip: (id) => http.delete(`/api/employee/trips/${id}`),
  fieldworkPage: (params) => http.get('/api/employee/fieldworks/page', { params }),
  createFieldwork: (payload) => http.post('/api/employee/fieldworks', payload),
  updateFieldwork: (id, payload) => http.put(`/api/employee/fieldworks/${id}`, payload),
  deleteFieldwork: (id) => http.delete(`/api/employee/fieldworks/${id}`),
  reimbursementPage: (params) => http.get('/api/employee/reimbursements/page', { params }),
  createReimbursement: (payload) => http.post('/api/employee/reimbursements', payload),
  updateReimbursement: (id, payload) => http.put(`/api/employee/reimbursements/${id}`, payload),
  auditReimbursement: (id, status) => http.post(`/api/employee/reimbursements/${id}/audit`, { status }),
  deleteReimbursement: (id) => http.delete(`/api/employee/reimbursements/${id}`),
}

export const propertyApi = {
  staffOptions: () => http.get('/api/property/staff-options'),
  uploadIcon: (formData) => http.post('/api/property/icons', formData),
  categories: (params) => http.get('/api/property/categories', { params }),
  categoryOptions: () => http.get('/api/property/categories/options'),
  createCategory: (payload) => http.post('/api/property/categories', payload),
  updateCategory: (id, payload) => http.put(`/api/property/categories/${id}`, payload),
  deactivateCategory: (id) => http.delete(`/api/property/categories/${id}`),
  assets: () => http.get('/api/property/assets/tree'),
  asset: (id) => http.get(`/api/property/assets/${id}`),
  createAsset: (payload) => http.post('/api/property/assets', payload),
  updateAsset: (id, payload) => http.put(`/api/property/assets/${id}`, payload),
  consumeAsset: (id, payload) => http.post(`/api/property/assets/${id}/consume`, payload),
  archiveAsset: (id, payload) => http.post(`/api/property/assets/${id}/archive`, payload),
  deleteAsset: (id) => http.delete(`/api/property/assets/${id}`),
  assetLogs: (id, params) => http.get(`/api/property/assets/${id}/logs`, { params }),
  fundPage: (params) => http.get('/api/property/funds/page', { params }),
  fundOptions: () => http.get('/api/property/funds/options'),
  fund: (id) => http.get(`/api/property/funds/${id}`),
  createFund: (payload) => http.post('/api/property/funds', payload),
  updateFund: (id, payload) => http.put(`/api/property/funds/${id}`, payload),
  transactFund: (id, payload) => http.post(`/api/property/funds/${id}/transactions`, payload),
  archiveFund: (id) => http.delete(`/api/property/funds/${id}`),
  fundLogs: (id, params) => http.get(`/api/property/funds/${id}/logs`, { params }),
  fundLogPage: (params) => http.get('/api/property/logs/funds', { params }),
  assetLogPage: (params) => http.get('/api/property/logs/assets', { params }),
  reservationList: () => http.get('/api/property/reservations'),
  uploadReservationImage: (formData) => http.post('/api/property/reservations/images', formData),
  reservation: (id) => http.get(`/api/property/reservations/${id}`),
  createReservation: (payload) => http.post('/api/property/reservations', payload),
  updateReservation: (id, payload) => http.put(`/api/property/reservations/${id}`, payload),
  updateReservationStatus: (id, payload) => http.put(`/api/property/reservations/${id}/status`, payload),
  deleteReservation: (id) => http.delete(`/api/property/reservations/${id}`),
  reservationLogs: (id, params) => http.get(`/api/property/reservations/${id}/logs`, { params }),
  subscriptionPage: (params) => http.get('/api/property/subscriptions/page', { params }),
  subscriptionSummary: () => http.get('/api/property/subscriptions/summary'),
  subscription: (id) => http.get(`/api/property/subscriptions/${id}`),
  createSubscription: (payload) => http.post('/api/property/subscriptions', payload),
  updateSubscription: (id, payload) => http.put(`/api/property/subscriptions/${id}`, payload),
  deleteSubscription: (id) => http.delete(`/api/property/subscriptions/${id}`),
}

export const inventoryApi = {
  list: (params) => http.get('/api/inventory', { params }),
  get: (id) => http.get(`/api/inventory/${id}`),
  create: (payload) => http.post('/api/inventory', payload),
  update: (id, payload) => http.put(`/api/inventory/${id}`, payload),
  delete: (id) => http.delete(`/api/inventory/${id}`),
  adjust: (id, delta, remark) => http.post(`/api/inventory/${id}/adjust`, { delta, remark }),
  logs: (params) => http.get('/api/inventory/logs', { params }),
}

export const productApi = {
  list: (params) => http.get('/api/products', { params }),
  get: (id) => http.get(`/api/products/${id}`),
  create: (payload) => http.post('/api/products', payload),
  update: (id, payload) => http.put(`/api/products/${id}`, payload),
  delete: (id) => http.delete(`/api/products/${id}`),
  uploadImage: (formData) => http.post('/api/products/image', formData),
}

export const agentApi = {
  permissions: (roleId) => http.get(`/api/agent/roles/${roleId}/permissions`),
  savePermissions: (roleId, grants) => http.put(`/api/agent/roles/${roleId}/permissions`, grants),
  profile: () => http.get('/api/agent/profile'),
  config: () => http.get('/api/agent/config'),
  saveConfig: (payload) => http.put('/api/agent/config', payload),
  chat: (payload) => http.post('/api/agent/chat', payload, { timeout: 120000 }),
  preview: (id) => http.get(`/api/agent/previews/${id}`),
  confirmPreview: (id, image) => {
    const payload = image ? new FormData() : null
    if (image) payload.append('image', image)
    return http.post(`/api/agent/previews/${id}/confirm`, payload, { timeout: 120000 })
  },
  cancelPreview: (id) => http.post(`/api/agent/previews/${id}/cancel`),
}

export const messageApi = {
  sentPage: (params) => http.get('/api/messages/sent/page', { params }),
  staffOptions: () => http.get('/api/messages/staff-options'),
  send: (payload) => http.post('/api/messages/send', payload),
}

export const todoApi = {
  list: (params) => http.get('/api/todos', { params }),
  categories: () => http.get('/api/todos/categories'),
  taskOptions: () => http.get('/api/todos/task-options'),
  get: (id) => http.get(`/api/todos/${id}`),
  create: (payload) => http.post('/api/todos', payload),
  update: (id, payload) => http.put(`/api/todos/${id}`, payload),
  updateStatus: (id, status) => http.put(`/api/todos/${id}/status`, { status }),
  delete: (id) => http.delete(`/api/todos/${id}`),
  uploadImage: (formData) => http.post('/api/todos/image', formData),
}
