import request from '../utils/request';

// 兼容后端 { code, message, data } 包装与直出数据
const unwrap = (res) => (res && typeof res === 'object' && 'data' in res ? res.data : res);

// ==================== 职员相关 ====================
export const staffApi = {
  /** 职员登录（仅接入 Java 服务的职员登录接口，管理员账号使用后台，不在此登录） */
  login: (username, password) =>
    request.post('/api/staff/login', { username, password }),
  /** 当前登录职员信息（含车牌号） */
  me: () => request.get('/api/staff/me').then(unwrap),
  /** 退出登录 */
  logout: () => request.post('/api/staff/logout'),
};

// ==================== 消息通知 ====================
export const messageApi = {
  /** 增量拉取消息（afterId 为本地已拉取的最后一条 receiverId，首次传 0） */
  pull: (params) =>
    request.get('/api/messages/pull', { params }).then(unwrap),
  /** 当前登录用户的消息分页 */
  page: (params) =>
    request.get('/api/messages/page', { params }).then(unwrap),
  /** 未读消息数 */
  unreadCount: () =>
    request.get('/api/messages/unread-count').then(unwrap),
  /** 标记单条接收记录已读 */
  markRead: (receiverId) =>
    request.post(`/api/messages/${receiverId}/read`).then(unwrap),
  /** 全部标记为已读 */
  markAllRead: () =>
    request.post('/api/messages/read-all').then(unwrap),
};

// ==================== 一对一聊天 ====================
export const chatApi = {
  /** 聊天联系人（全部职员，排除本人） */
  contacts: () => request.get('/api/chat/contacts').then(unwrap),
  /** 会话列表 */
  conversations: () => request.get('/api/chat/conversations').then(unwrap),
  /** 发起聊天：与指定职员创建或获取已有会话 */
  startConversation: (peerUsername) =>
    request.post('/api/chat/conversations', { peerUsername }).then(unwrap),
  /** 拉取会话消息（不传 afterId 返回最新消息；传 afterId 只拉新消息） */
  messages: (conversationId, params) =>
    request
      .get(`/api/chat/conversations/${conversationId}/messages`, { params })
      .then(unwrap),
  /** 发送聊天消息 */
  sendMessage: (conversationId, content) =>
    request
      .post(`/api/chat/conversations/${conversationId}/messages`, { content })
      .then(unwrap),
};

// ==================== 待办相关 ====================
export const todoApi = {
  /** 待办列表（仅当前登录用户创建的待办） */
  list: (params) => request.get('/api/todos', { params }).then(unwrap),
  /** 新建待办 */
  create: (payload) => request.post('/api/todos', payload).then(unwrap),
  update: (id, payload) => request.put(`/api/todos/${id}`, payload).then(unwrap),
  /** 更新待办状态：CREATED / PROCESSING / COMPLETED */
  updateStatus: (id, status) =>
    request.put(`/api/todos/${id}/status`, { status }).then(unwrap),
  /** 删除待办 */
  remove: (id) => request.delete(`/api/todos/${id}`).then(unwrap),
};

// ==================== 项目事务相关 ====================
export const projectApi = {
  /** 当前项目（可能为 null） */
  current: () => request.get('/api/projects/current').then(unwrap),
  /** 项目下的事务列表 */
  tasks: (projectId) =>
    request.get(`/api/projects/${projectId}/tasks`).then(unwrap),
  /** 更新事务状态：TODO / IN_PROGRESS / COMPLETED / CANCELLED */
  updateTaskStatus: (id, status) =>
    request.put(`/api/tasks/${id}/status`, { status }).then(unwrap),
  /** 新建项目事务（不传 ownerStaffId 时默认负责人为当前登录人） */
  createTask: (payload) =>
    request.post('/api/tasks', payload).then(unwrap),
  /** 查看事务详情（含子事务树、参与人） */
  taskTree: (id) => request.get(`/api/tasks/${id}/tree`).then(unwrap),
  /** 项目职员选项（用于展示负责人 / 参与人姓名） */
  staffOptions: () =>
    request.get('/api/projects/staff-options').then(unwrap),
};

// ==================== 员工考勤 / 请假 / 加班 / 出差 ====================
export const employeeApi = {
  /** 考勤记录分页（职员仅可见本人） */
  attendancePage: (params) =>
    request.get('/api/employee/attendance/page', { params }).then(unwrap),
  /** 新增考勤记录（补卡：职员提交进入待审批） */
  createAttendance: (payload) =>
    request.post('/api/employee/attendance', payload).then(unwrap),
  /** 员工打卡（当天首次为上班卡，之后为下班卡；可附带经纬度） */
  punchAttendance: (payload) =>
    request.post('/api/employee/attendance/punch', payload || {}).then(unwrap),
  /** 请假记录分页 */
  leavePage: (params) =>
    request.get('/api/employee/leaves/page', { params }).then(unwrap),
  /** 提交请假申请（职员自动归属本人，待审批） */
  createLeave: (payload) =>
    request.post('/api/employee/leaves', payload).then(unwrap),
  /** 加班记录分页 */
  overtimePage: (params) =>
    request.get('/api/employee/overtimes/page', { params }).then(unwrap),
  /** 新增加班记录（时长由服务端按起止时间计算） */
  createOvertime: (payload) =>
    request.post('/api/employee/overtimes', payload).then(unwrap),
  /** 出差记录分页 */
  tripPage: (params) =>
    request.get('/api/employee/trips/page', { params }).then(unwrap),
  /** 新增出差记录 */
  createTrip: (payload) =>
    request.post('/api/employee/trips', payload).then(unwrap),
};

// ==================== 财产管理：资金与资产 ====================
export const propertyApi = {
  /** 资金账户分页 */
  fundPage: (params) =>
    request.get('/api/property/funds/page', { params }).then(unwrap),
  /** 新建资金账户 */
  createFund: (payload) =>
    request.post('/api/property/funds', payload).then(unwrap),
  /** 启用中的资金分类选项 */
  categoryOptions: () =>
    request.get('/api/property/categories/options').then(unwrap),
  /** 资金流水分页 */
  fundLogs: (params) =>
    request.get('/api/property/logs/funds', { params }).then(unwrap),
  /** 资金收支记账（INCREASE 增加 / DECREASE 扣减） */
  transactFund: (fundId, payload) =>
    request.post(`/api/property/funds/${fundId}/transactions`, payload).then(unwrap),
  /** 资产树 */
  assetTree: () => request.get('/api/property/assets/tree').then(unwrap),
  /** 资产操作流水分页 */
  assetLogs: (params) =>
    request.get('/api/property/logs/assets', { params }).then(unwrap),
  /** 新建资产 */
  createAsset: (payload) =>
    request.post('/api/property/assets', payload).then(unwrap),
};

export default {
    staff: staffApi,
    message: messageApi,
    chat: chatApi,
    todo: todoApi,
  project: projectApi,
  employee: employeeApi,
  property: propertyApi,
};
