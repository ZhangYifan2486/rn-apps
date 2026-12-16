<template>
  <view class="page">
    <view v-if="loading" class="loading-tip">加载中...</view>

    <block v-else-if="detail">
      <!-- 状态卡片 -->
      <view class="card status-card">
        <view class="status-title">{{ statusText }}</view>
        <view class="status-desc">{{ statusDesc }}</view>
        <vi-status-tag class="status-tag" :status="detail.status" />
      </view>

      <!-- 访客信息 -->
      <view class="card">
        <view class="card-title">访客信息</view>
        <view class="info-row">
          <text class="info-label">姓名</text>
          <text class="info-value">{{ detail.visitorName || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">手机号</text>
          <text class="info-value">{{ detail.phone || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">身份证号</text>
          <text class="info-value">{{ detail.idCard || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">来访单位</text>
          <text class="info-value">{{ detail.company || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">车牌号</text>
          <text class="info-value">{{ detail.carNumber || '无' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">是否带电脑</text>
          <text class="info-value">{{ computerText }}</text>
        </view>
      </view>

      <!-- 来访安排 -->
      <view class="card">
        <view class="card-title">来访安排</view>
        <view class="info-row">
          <text class="info-label">对接人</text>
          <text class="info-value">{{ detail.staffName || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">来访时间</text>
          <text class="info-value">{{ formatDateTime(detail.startTime) }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">结束时间</text>
          <text class="info-value">{{ formatDateTime(detail.endTime) }}</text>
        </view>
        <view class="info-block">
          <text class="info-label">来访事务</text>
          <view class="info-matter">{{ detail.matter || '-' }}</view>
        </view>
      </view>

      <!-- 审批信息 -->
      <view class="card">
        <view class="card-title">审批信息</view>
        <view class="info-row">
          <text class="info-label">审批人</text>
          <text class="info-value">{{ detail.approverName || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">审批时间</text>
          <text class="info-value">{{ formatDateTime(detail.approveTime) }}</text>
        </view>
        <view class="info-block">
          <text class="info-label">审批意见</text>
          <view class="info-matter">{{ detail.remark || '无' }}</view>
        </view>
      </view>

      <button v-if="detail.status === APPLY_STATUS.PENDING" class="btn-plain" @click="handleCancel">
        撤销申请
      </button>
    </block>

    <view v-else class="empty">
      <view class="empty-title">未找到申请记录</view>
      <button class="btn-plain empty-btn" @click="goList">返回列表</button>
    </view>
  </view>
</template>

<script setup>
import { ref, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import viStatusTag from '@/components/vi-status-tag/vi-status-tag.vue'
import { formatDateTime } from '@/utils/validate.js'
import { APPLY_STATUS, APPLY_STATUS_TEXT } from '@/config/index.js'

const detail = ref(null)
const loading = ref(true)
const applyId = ref('')

const statusText = computed(() => (detail.value ? APPLY_STATUS_TEXT[detail.value.status] || '未知状态' : ''))

// 后端可能返回 1/0、true/false 或 '1'/'0'，统一展示
const computerText = computed(() => {
  const value = detail.value ? detail.value.hasComputer : undefined
  if (value === undefined || value === null || value === '') return '-'
  return value === true || String(value) === '1' ? '是' : '否'
})

const statusDesc = computed(() => {
  if (!detail.value) return ''
  switch (detail.value.status) {
    case APPLY_STATUS.PENDING:
      return '申请已提交，等待厂区对接人审批'
    case APPLY_STATUS.PASSED:
      return '审批已通过，请到门卫处领取 NFC 访客卡'
    case APPLY_STATUS.REJECTED:
      return '申请已被驳回，如有疑问请联系对接人'
    case APPLY_STATUS.FINISHED:
      return '本次来访已结束，感谢您的到访'
    default:
      return ''
  }
})

// TODO 待接入：申请详情接口（原占位接口为杜撰，已移除）
function loadDetail() {
  detail.value = null
  loading.value = false
}

// TODO 待接入：撤销申请接口（原占位接口为杜撰，已移除）
function handleCancel() {
  uni.showToast({ title: '撤销接口待接入', icon: 'none' })
}

const goList = () => {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
  } else {
    uni.redirectTo({ url: '/pages/apply/list' })
  }
}

onLoad((options) => {
  applyId.value = (options && options.id) || ''
  if (!applyId.value) {
    loading.value = false
    return
  }
  loadDetail()
})
</script>

<style lang="scss" scoped>
.loading-tip {
  text-align: center;
  color: #a0aec0;
  padding: 120rpx 0;
}

.status-card {
  text-align: center;
  padding: 44rpx 28rpx;
}

.status-title {
  font-size: 40rpx;
  font-weight: 600;
}

.status-desc {
  font-size: 26rpx;
  color: #8a8f99;
  margin: 16rpx 0 20rpx;
}

.info-row {
  display: flex;
  font-size: 28rpx;
  padding: 14rpx 0;
}

.info-label {
  width: 180rpx;
  flex-shrink: 0;
  color: #8a8f99;
}

.info-value {
  flex: 1;
  color: #1f2933;
}

.info-block {
  padding: 14rpx 0;
  font-size: 28rpx;
}

.info-matter {
  margin-top: 12rpx;
  padding: 20rpx;
  background-color: #f7fafc;
  border-radius: 12rpx;
  color: #4a5568;
  font-size: 26rpx;
  line-height: 1.7;
}

.empty {
  text-align: center;
  padding: 160rpx 40rpx;
}

.empty-title {
  font-size: 32rpx;
  color: #4a5568;
  margin-bottom: 24rpx;
}

.empty-btn {
  width: 320rpx;
  margin: 0 auto;
}
</style>
