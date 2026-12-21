<template>
  <view class="page">
    <!-- 未登录 -->
    <view v-if="needLogin" class="empty">
      <view class="empty-title">登录后查看申请记录</view>
      <view class="text-tip">微信登录后可查看本人的全部来访申请</view>
      <button class="btn-primary empty-btn" @click="goLogin">去登录</button>
    </view>

    <block v-else>
      <!-- 状态筛选 -->
      <view class="tabs">
        <view
          v-for="tab in tabs"
          :key="tab.value"
          class="tab"
          :class="{ 'tab--active': status === tab.value }"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </view>
      </view>

      <!-- 列表 -->
      <block v-if="list.length">
        <view v-for="item in list" :key="item.id" class="card apply-card" @click="goDetail(item)">
          <view class="row-between">
            <text class="apply-name">{{ item.fromCompany || '来访申请' }}</text>
            <vi-status-tag :status="item.status" />
          </view>
          <view class="apply-row">
            <text class="apply-label">来访地点</text>
            <text class="apply-value">{{ item.workLocation || '-' }}</text>
          </view>
          <view class="apply-row">
            <text class="apply-label">对接人</text>
            <text class="apply-value">{{ item.staffName || '-' }}</text>
          </view>
          <view class="apply-row">
            <text class="apply-label">来访时间</text>
            <text class="apply-value">{{ formatDateTime(item.startTime) }} ~ {{ formatDateTime(item.endTime) }}</text>
          </view>
          <view class="apply-row">
            <text class="apply-label">来访事务</text>
            <text class="apply-value apply-value--matter">{{ item.matter || '-' }}</text>
          </view>
        </view>

        <view class="list-footer">
          <text v-if="loading">加载中...</text>
          <button v-else-if="loadFailed" class="btn-plain" @click="loadList(false)">加载失败，点击重试</button>
          <text v-else-if="finished">没有更多了</text>
        </view>
      </block>

      <view v-else-if="loadFailed" class="empty">
        <view class="empty-title">申请记录加载失败</view>
        <button class="btn-primary empty-btn" @click="loadList(true)">重新加载</button>
      </view>

      <!-- 空态 -->
      <view v-else-if="!loading" class="empty">
        <view class="empty-title">暂无申请记录</view>
        <view class="text-tip">提交来访申请后可在此查看审批进度</view>
        <button class="btn-primary empty-btn" @click="goApply">去提交申请</button>
      </view>

      <view v-else class="empty">
        <view class="text-tip">正在加载...</view>
      </view>
    </block>
  </view>
</template>

<script setup>
import { myApplications, toApplication } from '@/api/visitor.js'
import { ref } from 'vue'
import { onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import viStatusTag from '@/components/vi-status-tag/vi-status-tag.vue'
import { formatDateTime } from '@/utils/validate.js'
import { storage } from '@/utils/storage.js'
import { REFRESH_KEY, TOKEN_KEY } from '@/config/index.js'

const tabs = [
  { label: '全部', value: '' },
  { label: '待审批', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已驳回', value: 2 },
]

const list = ref([])
const status = ref('')
const pageNum = ref(1)
const loading = ref(false)
const loadFailed = ref(false)
const finished = ref(false)
const needLogin = ref(false)

let sequence = 0
async function loadList(reset) {
  if (!reset && (loading.value || finished.value)) return
  const current = ++sequence
  if (reset) {
    pageNum.value = 1
    finished.value = false
    list.value = []
  }
  loadFailed.value = false
  loading.value = true
  try {
    const result = await myApplications(pageNum.value, status.value)
    if (current !== sequence) return
    list.value = list.value.concat(result.records.map(toApplication))
    pageNum.value++
    finished.value = !result.records.length || list.value.length >= Number(result.total)
  } catch {
    if (current !== sequence) return
    loadFailed.value = true
    needLogin.value = !storage.get(TOKEN_KEY, '')
  } finally {
    if (current === sequence) {
      loading.value = false
      uni.stopPullDownRefresh()
    }
  }
}

function changeStatus(value) {
  if (status.value === value) return
  status.value = value
  list.value = []
  loadList(true)
}

const goDetail = (item) => uni.navigateTo({ url: `/pages/apply/detail?id=${item.id}` })
// apply/index 是 tabBar 页面，必须用 switchTab
const goApply = () => uni.switchTab({ url: '/pages/apply/index' })
const goLogin = () => uni.switchTab({ url: '/pages/mine/index' })

onShow(() => {
  if (!storage.get(TOKEN_KEY, '')) {
    needLogin.value = true
    list.value = []
    return
  }
  needLogin.value = false

  // 提交申请后返回列表时自动刷新
  const needRefresh = storage.get(REFRESH_KEY, false)
  if (needRefresh) storage.remove(REFRESH_KEY)
  loadList(true)
})

onPullDownRefresh(() => {
  if (needLogin.value) {
    uni.stopPullDownRefresh()
    return
  }
  loadList(true)
})

onReachBottom(() => {
  if (needLogin.value || loadFailed.value) return
  loadList(false)
})
</script>

<style lang="scss" scoped>
.tabs {
  display: flex;
  background-color: #ffffff;
  border-radius: 16rpx;
  padding: 12rpx;
  margin-bottom: 24rpx;
}

.tab {
  flex: 1;
  text-align: center;
  font-size: 28rpx;
  color: #4a5568;
  padding: 16rpx 0;
  border-radius: 12rpx;
}

.tab--active {
  background-color: #ebf4ff;
  color: #2b6cb0;
  font-weight: 600;
}

.apply-card {
  padding: 28rpx;
}

.apply-name {
  font-size: 32rpx;
  font-weight: 600;
}

.apply-row {
  display: flex;
  margin-top: 14rpx;
  font-size: 26rpx;
}

.apply-label {
  width: 140rpx;
  flex-shrink: 0;
  color: #8a8f99;
}

.apply-value {
  flex: 1;
  color: #4a5568;
}

.apply-value--matter {
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.list-footer {
  text-align: center;
  font-size: 24rpx;
  color: #a0aec0;
  padding: 20rpx 0 40rpx;
}

.empty {
  text-align: center;
  padding: 120rpx 40rpx;
}

.empty-title {
  font-size: 32rpx;
  color: #4a5568;
  margin-bottom: 12rpx;
}

.empty-btn {
  width: 320rpx;
  margin: 40rpx auto 0;
}
</style>
