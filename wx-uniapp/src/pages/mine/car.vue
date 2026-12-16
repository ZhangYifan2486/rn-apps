<template>
  <view class="page">
    <view class="card">
      <view class="card-title">已登记车牌</view>

      <block v-if="list.length">
        <view class="car-item" v-for="item in list" :key="item.id">
          <view class="car-plate">{{ item.carNumber }}</view>
          <text class="car-del" @click="handleDelete(item)">删除</text>
        </view>
      </block>

      <view v-else-if="!loading" class="text-tip empty-tip">暂无登记车牌，添加后车辆进出厂区门岗可直接识别</view>
      <view v-else class="text-tip empty-tip">加载中...</view>

      <button class="btn-primary" @click="openDialog">添加车牌</button>
    </view>

    <view class="notice">
      说明：车牌号用于门岗车辆识别，请与行驶证保持一致；如车牌变更请及时更新，最多可登记 3 个车牌。
    </view>

    <!-- 添加车牌弹层 -->
    <view v-if="dialogVisible" class="mask" @click="closeDialog">
      <view class="dialog" @click.stop>
        <view class="dialog-title">添加车牌号</view>
        <input
          class="dialog-input"
          v-model="carInput"
          :focus="dialogVisible"
          placeholder="如：粤A12345 / 京AD12345"
          placeholder-class="form-placeholder"
          maxlength="8"
        />
        <view class="dialog-tip">请输入完整车牌号，不区分大小写</view>
        <view class="dialog-actions">
          <view class="dialog-btn" @click="closeDialog">取消</view>
          <view class="dialog-btn dialog-btn--primary" @click="handleAdd">确定</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { isCarNumber } from '@/utils/validate.js'
import { storage } from '@/utils/storage.js'
import { TOKEN_KEY } from '@/config/index.js'

const MAX_CAR = 3

const list = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const carInput = ref('')

function toast(title) {
  uni.showToast({ title, icon: 'none' })
}

// TODO 待接入：车牌列表接口（原占位接口为杜撰，已移除）
function loadList() {
  list.value = []
  loading.value = false
}

function openDialog() {
  if (list.value.length >= MAX_CAR) {
    toast(`最多登记 ${MAX_CAR} 个车牌`)
    return
  }
  carInput.value = ''
  dialogVisible.value = true
}

function closeDialog() {
  dialogVisible.value = false
}

// TODO 待接入：新增车牌接口（原占位接口为杜撰，已移除）
function handleAdd() {
  const plate = carInput.value.trim().toUpperCase()
  if (!isCarNumber(plate)) {
    toast('车牌号格式不正确')
    return
  }
  toast('车牌接口待接入')
}

// TODO 待接入：删除车牌接口（原占位接口为杜撰，已移除）
function handleDelete() {
  toast('车牌接口待接入')
}

// 返回上一页；若本页是启动页（栈内无上一页）则回到「我的」
function goBack() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
  } else {
    uni.switchTab({ url: '/pages/mine/index' })
  }
}

onShow(() => {
  if (!storage.get(TOKEN_KEY, '')) {
    toast('请先登录')
    setTimeout(goBack, 1200)
    return
  }
  loadList()
})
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
  width: 600rpx;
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
  font-size: 32rpx;
  letter-spacing: 4rpx;
  text-align: center;
}

.dialog-tip {
  font-size: 22rpx;
  color: #a0aec0;
  margin-top: 16rpx;
  text-align: center;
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
</style>
