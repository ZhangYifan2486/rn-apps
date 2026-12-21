<template>
  <view class="page">
    <!-- 用户信息卡片 -->
    <view class="profile">
      <view class="profile-avatar">{{ avatarText }}</view>
      <view class="profile-main">
        <view class="profile-phone">{{ isLogin ? (profile.name || '微信访客') : '未登录' }}</view>
        <view class="profile-desc">
          {{ isLogin ? (profile.phone ? maskPhone(profile.phone) : '首次申请时填写姓名和手机号') : '登录后可提交申请、查看记录' }}
        </view>
      </view>
      <button
        v-if="!isLogin"
        class="auth-btn"
        :loading="logging"
        :disabled="logging"
        @click="login"
      >
        微信一键登录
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
          <view class="text-tip">查看审批通过的车牌</view>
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

  </view>
</template>

<script setup>
import { computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { maskPhone } from '@/utils/validate.js'
import { APP_VERSION as version } from '@/config/index.js'
import { isLogin, profile, login, logging, signOut, refreshProfile } from '@/utils/visitorSession.js'

const avatarText = computed(() => isLogin.value ? (profile.value.name || '访').slice(0, 1) : '未')
const carSummary = computed(() => isLogin.value ? profile.value.car || '未登记' : '')

function handleLogout() {
  uni.showModal({
    title: '退出登录',
    content: '确认退出当前访客账号？',
    success: res => { if (res.confirm) signOut() }
  })
}

const requireLogin = () => {
  if (isLogin.value) return true
  uni.showToast({ title: '请先微信登录', icon: 'none' })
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

onShow(refreshProfile)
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
