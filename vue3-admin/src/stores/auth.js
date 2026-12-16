import { defineStore } from 'pinia'
import { authApi, staffApi } from '../api'

function readMenus() {
  try {
    return JSON.parse(localStorage.getItem('admin_menus') || '[]')
  } catch {
    return []
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('admin_token') || '',
    username: localStorage.getItem('admin_username') || '',
    displayName: localStorage.getItem('admin_display_name') || '',
    userType: localStorage.getItem('admin_user_type') || 'ADMIN',
    userId: Number(localStorage.getItem('admin_user_id')) || null,
    role: localStorage.getItem('admin_role') || '',
    menus: readMenus(),
  }),
  getters: {
    isAuthenticated: (state) => Boolean(state.token),
    // 审批权限：管理员，或 leader 角色（sys_role id=1）的职员
    canAudit: (state) => state.userType === 'ADMIN' || String(state.role) === '1',
  },
  actions: {
    setSession(data, userType = 'ADMIN') {
      this.token = data.token
      this.username = data.username
      this.displayName = data.name || data.username
      this.userType = userType
      this.userId = userType === 'STAFF' ? data.id : null
      this.role = userType === 'STAFF' ? (data.role || '') : ''
      this.menus = data.menus || []
      localStorage.setItem('admin_token', this.token)
      localStorage.setItem('admin_username', this.username)
      localStorage.setItem('admin_display_name', this.displayName)
      localStorage.setItem('admin_user_type', this.userType)
      if (this.userId == null) {
        localStorage.removeItem('admin_user_id')
      } else {
        localStorage.setItem('admin_user_id', String(this.userId))
      }
      if (this.role) {
        localStorage.setItem('admin_role', this.role)
      } else {
        localStorage.removeItem('admin_role')
      }
      localStorage.setItem('admin_menus', JSON.stringify(this.menus))
    },
    setMenus(menus) {
      this.menus = menus || []
      localStorage.setItem('admin_menus', JSON.stringify(this.menus))
    },
    async syncStaffProfile() {
      if (this.userType !== 'STAFF') return
      try {
        const me = await staffApi.me()
        if (me?.role != null) {
          this.role = String(me.role)
          localStorage.setItem('admin_role', this.role)
        }
      } catch {
        // 获取失败时保留现有角色信息，不阻塞页面
      }
    },
    clearSession() {
      this.token = ''
      this.username = ''
      this.displayName = ''
      this.userType = 'ADMIN'
      this.userId = null
      this.role = ''
      this.menus = []
      localStorage.removeItem('admin_token')
      localStorage.removeItem('admin_username')
      localStorage.removeItem('admin_display_name')
      localStorage.removeItem('admin_user_type')
      localStorage.removeItem('admin_user_id')
      localStorage.removeItem('admin_role')
      localStorage.removeItem('admin_menus')
    },
    async login(credentials, userType = 'ADMIN') {
      const data = userType === 'STAFF'
        ? await staffApi.login(credentials)
        : await authApi.login(credentials)
      this.setSession(data, userType)
      return data
    },
    async logout() {
      try {
        if (this.userType === 'STAFF') {
          await staffApi.logout()
        } else {
          await authApi.logout()
        }
      } finally {
        this.clearSession()
      }
    },
  },
})
