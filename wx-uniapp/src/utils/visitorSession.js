import { ref, computed } from 'vue'
import { loginByCode, getProfile, logout } from '@/api/user.js'
import { storage } from '@/utils/storage.js'
import { clearSession } from '@/utils/request.js'
import { TOKEN_KEY, PROFILE_KEY } from '@/config/index.js'

const token = ref(storage.get(TOKEN_KEY, ''))
export const profile = ref(token.value ? storage.get(PROFILE_KEY, {}) : {})
export const isLogin = computed(() => !!token.value)
export const logging = ref(false)
let version = 0

uni.$on('visitor-logout', () => {
  version++
  token.value = ''
  profile.value = {}
})

export function saveProfile({ name, phone, car }) {
  if (!token.value) return
  version++
  profile.value = { name: name || '', phone: phone || '', car: car || '' }
  storage.set(PROFILE_KEY, profile.value)
}

export async function refreshProfile() {
  if (!token.value) return
  const current = version
  try {
    const data = await getProfile()
    if (current === version) saveProfile(data)
  } catch (error) {
    if (current === version && error.code === 404) clearSession()
  }
}

export async function login() {
  if (logging.value || isLogin.value) return
  logging.value = true
  try {
    const code = await new Promise(resolve => uni.login({
      provider: 'weixin', success: res => resolve(res.code), fail: () => resolve('')
    }))
    if (!code) return uni.showToast({ title: '无法获取微信登录凭证', icon: 'none' })
    const data = await loginByCode(code)
    if (!data?.token || !storage.set(TOKEN_KEY, data.token)) {
      return uni.showToast({ title: '未能保存登录凭证', icon: 'none' })
    }
    storage.remove('openid')
    storage.remove('phone')
    token.value = data.token
    saveProfile(data)
    uni.showToast({ title: '登录成功' })
  } catch {
    // 请求层统一提示接口错误
  } finally {
    logging.value = false
  }
}

export async function signOut() {
  try {
    await logout()
    clearSession()
    uni.showToast({ title: '已退出登录', icon: 'none' })
  } catch {
    // 401 已清理缓存，网络错误时保留会话供重试
  }
}
