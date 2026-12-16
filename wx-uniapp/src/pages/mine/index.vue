<template>
  <view class="page">
    <!-- 用户信息卡片 -->
    <view class="profile">
      <view class="profile-avatar">{{ avatarText }}</view>
      <view class="profile-main">
        <view class="profile-phone">{{ isLogin ? maskPhone(phone) : '未登录' }}</view>
        <view class="profile-desc">
          {{ isLogin ? '访客用户 · 手机号已授权' : '授权手机号后可提交申请、查看记录' }}
        </view>
      </view>
      <button
        v-if="!isLogin"
        class="auth-btn"
        open-type="getPhoneNumber"
        :loading="logging"
        @getphonenumber="onGetPhoneNumber"
      >
        手机号登录
      </button>
    </view>

    <!-- 功能菜单 -->
    <view class="card">
      <view class="menu" @click="goList">
        <view class="menu-icon menu-icon--blue">单</view>
        <view class="menu-main">
          <view class="menu-title">我的申请记录</view>
          <view class="text-tip">查看申请进度与审批结果</view>
        </view>
        <text class="menu-arrow">›</text>
      </view>

      <view class="menu" @click="goCar">
        <view class="menu-icon menu-icon--green">牌</view>
        <view class="menu-main">
          <view class="menu-title">我的车牌号</view>
          <view class="text-tip">登记车牌，门岗车辆快速识别</view>
        </view>
        <text class="menu-value">{{ carSummary }}</text>
        <text class="menu-arrow">›</text>
      </view>

      <view class="menu" @click="goHelp">
        <view class="menu-icon menu-icon--orange">帮</view>
        <view class="menu-main">
          <view class="menu-title">帮助说明</view>
          <view class="text-tip">来访须知与 NFC 卡片使用说明</view>
        </view>
        <text class="menu-arrow">›</text>
      </view>
    </view>

    <button v-if="isLogin" class="btn-plain logout-btn" @click="handleLogout">退出登录</button>

    <view class="footer-tip">厂区访客通行 · v{{ version }}</view>

    <!-- 昵称确认弹层：手机号授权成功后询问是否使用微信昵称 -->
    <view v-if="nicknameVisible" class="mask" @click="cancelNickname">
      <view class="dialog" @click.stop>
        <view class="dialog-title">使用微信昵称</view>
        <input
          class="dialog-input"
          type="nickname"
          :focus="nicknameFocus"
          v-model="nicknameInput"
          placeholder="点击键盘上方「使用微信昵称」"
          placeholder-class="form-placeholder"
          maxlength="20"
          @blur="onNicknameBlur"
        />
        <view class="dialog-tip">微信不提供自动获取，需在键盘上方点一下「使用微信昵称」，也可手动输入</view>
        <view class="dialog-actions">
          <view class="dialog-btn" @click="cancelNickname">取消</view>
          <view class="dialog-btn dialog-btn--primary" @click="confirmNickname">确定并登录</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { wxPhoneLogin } from '@/api/user.js'
import { storage } from '@/utils/storage.js'
import { maskPhone } from '@/utils/validate.js'
import { TOKEN_KEY, PROFILE_KEY, PHONE_KEY, OPENID_KEY, APP_VERSION } from '@/config/index.js'

const version = APP_VERSION
const isLogin = ref(false)
const phone = ref('')
const logging = ref(false)
const carList = ref([])
// 昵称确认弹层：手机号授权成功后询问用户是否使用微信昵称
const nicknameVisible = ref(false)
const nicknameFocus = ref(false)
const nicknameInput = ref('')
// 暂存手机号授权结果，等昵称确认后一起提交
let pendingLogin = null

const avatarText = computed(() => (isLogin.value ? '访' : '未'))
const carSummary = computed(() => {
  if (!carList.value.length) return isLogin.value ? '未登记' : ''
  const first = carList.value[0].carNumber || ''
  return carList.value.length > 1 ? `${first} 等${carList.value.length}个` : first
})

function toast(title) {
  uni.showToast({ title, icon: 'none' })
}

function syncLocalProfile() {
  const token = storage.get(TOKEN_KEY, '')
  const profile = storage.get(PROFILE_KEY, null)
  isLogin.value = !!token
  phone.value = (profile && profile.phone) || storage.get(PHONE_KEY, '')
}

// type="nickname" 的快捷填充在失焦时才回填，这里同步一次确保取值可靠
function onNicknameBlur(e) {
  nicknameInput.value = ((e && e.detail && e.detail.value) || '').trim()
}

// TODO 待接入：已登记车牌列表接口（原占位接口为杜撰，已移除）
function loadCarList() {
  carList.value = []
}

function getWxLoginCode() {
  return new Promise((resolve, reject) => {
    uni.login({
      provider: 'weixin',
      success: (res) => (res && res.code ? resolve(res.code) : reject(new Error('获取登录凭证失败'))),
      fail: reject,
    })
  })
}

// 第一步：手机号授权成功后，弹出昵称确认弹层
async function onGetPhoneNumber(e) {
  const detail = e.detail || {}
  if (!detail.code) {
    // 用户点击了"拒绝"或当前环境不支持
    toast('已取消授权，无法获取手机号')
    return
  }
  if (logging.value) return

  logging.value = true
  try {
    const code = await getWxLoginCode()
    pendingLogin = { code, phoneCode: detail.code }
    openNicknameDialog()
  } catch (err) {
    console.error('[mine] get login code failed', err)
    toast('获取登录凭证失败')
  } finally {
    logging.value = false
  }
}

// 弹层渲染完成后再聚焦，确保真机能拉起键盘并出现「使用微信昵称」入口
function openNicknameDialog() {
  nicknameInput.value = ''
  nicknameFocus.value = false
  nicknameVisible.value = true
  setTimeout(() => {
    nicknameFocus.value = true
  }, 150)
}

function cancelNickname() {
  nicknameVisible.value = false
  nicknameFocus.value = false
  pendingLogin = null
  toast('已取消登录')
}

// 微信昵称在输入框失焦时才回填，延迟取值避免拿到空值
function confirmNickname() {
  setTimeout(submitLogin, 50)
}

// 第二步：昵称确认后，连同 code / phoneCode 一起提交
async function submitLogin() {
  if (!pendingLogin) return

  const name = nicknameInput.value.trim()
  if (!name) {
    toast('请点击键盘上方「使用微信昵称」，或手动输入')
    return
  }

  nicknameVisible.value = false
  nicknameFocus.value = false
  logging.value = true
  try {
    const res = await wxPhoneLogin({
      code: pendingLogin.code,
      phoneCode: pendingLogin.phoneCode,
      name,
    })
    const data = res || {}

    storage.set(TOKEN_KEY, data.token || '')
    storage.set(PROFILE_KEY, { phone: data.phone || '', name })
    if (data.phone) storage.set(PHONE_KEY, data.phone)
    // 申请单需要 openid，登录响应返回时缓存一份
    if (data.openid) storage.set(OPENID_KEY, data.openid)

    syncLocalProfile()
    loadCarList()
    uni.showToast({ title: '登录成功', icon: 'success' })
  } catch (err) {
    console.error('[mine] login failed', err)
  } finally {
    logging.value = false
    pendingLogin = null
  }
}

function handleLogout() {
  uni.showModal({
    title: '提示',
    content: '确定要退出登录吗？',
    success: (res) => {
      if (!res.confirm) return
      // 后端暂未提供退出接口，仅清理本地登录态
      storage.remove(TOKEN_KEY)
      storage.remove(PROFILE_KEY)
      storage.remove(PHONE_KEY)
      syncLocalProfile()
      carList.value = []
      uni.showToast({ title: '已退出登录', icon: 'none' })
    },
  })
}

const requireLogin = () => {
  if (isLogin.value) return true
  toast('请先授权手机号登录')
  return false
}

const goList = () => {
  if (!requireLogin()) return
  uni.navigateTo({ url: '/pages/apply/list' })
}

const goCar = () => {
  if (!requireLogin()) return
  uni.navigateTo({ url: '/pages/mine/car' })
}

const goHelp = () => uni.navigateTo({ url: '/pages/help/help' })

onShow(() => {
  syncLocalProfile()
  loadCarList()
})
</script>

<style lang="scss" scoped>
.profile {
  display: flex;
  align-items: center;
  background: linear-gradient(135deg, #3182ce 0%, #2b6cb0 100%);
  border-radius: 20rpx;
  padding: 40rpx 32rpx;
  margin-bottom: 24rpx;
  color: #ffffff;
  box-shadow: 0 10rpx 24rpx rgba(43, 108, 176, 0.25);
}

.profile-avatar {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  background-color: rgba(255, 255, 255, 0.22);
  text-align: center;
  line-height: 100rpx;
  font-size: 36rpx;
  margin-right: 24rpx;
  flex-shrink: 0;
}

.profile-main {
  flex: 1;
  min-width: 0;
}

.profile-phone {
  font-size: 38rpx;
  font-weight: 600;
}

.profile-desc {
  font-size: 24rpx;
  opacity: 0.88;
  margin-top: 10rpx;
}

.auth-btn {
  background-color: #ffffff;
  color: #2b6cb0;
  font-size: 26rpx;
  border-radius: 40rpx;
  height: 68rpx;
  line-height: 68rpx;
  padding: 0 28rpx;
  margin: 0;
  flex-shrink: 0;

  &::after {
    border: none;
  }
}

.menu {
  display: flex;
  align-items: center;
  padding: 26rpx 0;
  border-bottom: 1rpx solid #eef0f3;

  &:last-child {
    border-bottom: none;
  }
}

.menu-icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  color: #ffffff;
  font-size: 30rpx;
  text-align: center;
  line-height: 72rpx;
  margin-right: 24rpx;
  flex-shrink: 0;
}

.menu-icon--blue {
  background-color: #3182ce;
}

.menu-icon--green {
  background-color: #38a169;
}

.menu-icon--orange {
  background-color: #dd6b20;
}

.menu-main {
  flex: 1;
  min-width: 0;
}

.menu-title {
  font-size: 30rpx;
  color: #1f2933;
}

.menu-value {
  font-size: 26rpx;
  color: #8a8f99;
  margin-right: 12rpx;
  max-width: 280rpx;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.menu-arrow {
  color: #cbd5e0;
  font-size: 40rpx;
}

/* 昵称确认弹层 */
.mask {
  position: fixed;
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}

.dialog {
  width: 620rpx;
  background-color: #ffffff;
  border-radius: 20rpx;
  padding: 40rpx 36rpx 24rpx;
}

.dialog-title {
  font-size: 32rpx;
  font-weight: 600;
  text-align: center;
  margin-bottom: 32rpx;
}

.dialog-input {
  height: 88rpx;
  background-color: #f7fafc;
  border-radius: 12rpx;
  padding: 0 24rpx;
  font-size: 30rpx;
  text-align: center;
}

.dialog-tip {
  font-size: 22rpx;
  color: #a0aec0;
  margin-top: 16rpx;
  text-align: center;
  line-height: 1.7;
}

.dialog-actions {
  display: flex;
  margin-top: 36rpx;
}

.dialog-btn {
  flex: 1;
  text-align: center;
  font-size: 30rpx;
  color: #718096;
  padding: 24rpx 0;
}

.dialog-btn--primary {
  color: #2b6cb0;
  font-weight: 600;
}

.logout-btn {
  margin-top: 40rpx;
  color: #718096;
  border-color: #e2e8f0;
}

.footer-tip {
  text-align: center;
  font-size: 24rpx;
  color: #cbd5e0;
  padding: 30rpx 0 40rpx;
}
</style>
