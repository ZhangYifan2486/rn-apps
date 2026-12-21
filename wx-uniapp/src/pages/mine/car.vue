<template>
  <view class="page">
    <view class="card">
      <view class="card-title">已登记车牌</view>

      <view v-if="profile.car" class="car-item">
        <view class="car-plate">{{ profile.car }}</view>
        <text class="car-del" @click="handleDelete">删除</text>
      </view>
      <view v-else class="text-tip empty-tip">暂无登记车牌</view>
    </view>
    <view class="notice">在来访申请中填写车牌，审批通过后自动更新。</view>
  </view>
</template>

<script setup>
import { onShow } from '@dcloudio/uni-app'
import { deleteCar } from '@/api/user.js'
import { profile, refreshProfile, saveProfile, isLogin } from '@/utils/visitorSession.js'

onShow(() => {
  if (isLogin.value) refreshProfile()
  else uni.switchTab({ url: '/pages/mine/index' })
})

function handleDelete() {
  uni.showModal({
    title: '删除车牌',
    content: '确认删除当前登记的车牌？',
    success: async res => {
      if (!res.confirm) return
      try {
        await deleteCar()
        saveProfile({ ...profile.value, car: '' })
      } catch {
        // 请求层已提示
      }
    }
  })
}
</script>

<style lang="scss" scoped>
.car-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 24rpx;
  background-color: #f7fafc;
  border-radius: 12rpx;
  margin-bottom: 16rpx;
}

.car-plate {
  font-size: 32rpx;
  font-weight: 600;
  letter-spacing: 2rpx;
  color: #1f2933;
}

.car-del {
  font-size: 26rpx;
  color: #c53030;
  padding: 6rpx 12rpx;
}

.empty-tip {
  padding: 30rpx 0 10rpx;
  line-height: 1.7;
}

.notice {
  font-size: 24rpx;
  color: #a0aec0;
  padding: 8rpx 12rpx 0;
  line-height: 1.7;
}

</style>
