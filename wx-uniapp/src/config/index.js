/**
 * 全局配置：环境变量、常量、业务枚举
 * 接口地址统一在 .env.development / .env.production 中维护
 */

// 接口基础地址（Vite 环境变量必须以 VITE_ 开头才能在客户端读取）
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

// 应用信息
export const APP_NAME = '厂区访客通行'
export const APP_VERSION = '1.0.0'

// 请求超时时间（毫秒）
export const REQUEST_TIMEOUT = 15000

// 本地缓存 key（统一带前缀，避免和其他项目冲突）
export const STORAGE_PREFIX = 'visitor_'
export const TOKEN_KEY = 'token'
export const PROFILE_KEY = 'profile'
// 访客手机号，作为"我的申请"的查询标识
export const PHONE_KEY = 'phone'
// 微信 openid（登录接口返回后缓存，用于访客身份同步）
export const OPENID_KEY = 'openid'
// 需要刷新列表的标记，提交申请成功后置位
export const REFRESH_KEY = 'need_refresh'

// 后端统一返回格式 { code, msg, data }
export const SUCCESS_CODE = 200
export const UNAUTHORIZED_CODE = 401
export const FORBIDDEN_CODE = 403

// 访客申请状态枚举（与后端约定保持一致）
export const APPLY_STATUS = {
  PENDING: 0,
  PASSED: 1,
  REJECTED: 2,
  FINISHED: 3,
}

export const APPLY_STATUS_TEXT = {
  [APPLY_STATUS.PENDING]: '待审批',
  [APPLY_STATUS.PASSED]: '审批通过',
  [APPLY_STATUS.REJECTED]: '已驳回',
  [APPLY_STATUS.FINISHED]: '来访已结束',
}

// 状态对应的主题色
export const APPLY_STATUS_THEME = {
  [APPLY_STATUS.PENDING]: 'warning',
  [APPLY_STATUS.PASSED]: 'success',
  [APPLY_STATUS.REJECTED]: 'error',
  [APPLY_STATUS.FINISHED]: 'info',
}

// 列表分页默认每页条数
export const PAGE_SIZE = 10
