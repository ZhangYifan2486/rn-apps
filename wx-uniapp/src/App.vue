<script setup>
import { onLaunch, onShow, onHide } from '@dcloudio/uni-app'

onLaunch(() => {
  // 小程序启动：可在此做登录态校验、版本更新提示等
  console.log('[App] Launch')
})

onShow(() => {
  console.log('[App] Show')
})

onHide(() => {
  console.log('[App] Hide')
})
</script>

<style lang="scss">
/* 全局公共样式 */
page {
  background-color: #f5f6f8;
  color: #1f2933;
  font-size: 28rpx;
  line-height: 1.6;
  -webkit-font-smoothing: antialiased;
}

.page {
  padding: 24rpx;
  box-sizing: border-box;
}

/* 卡片 */
.card {
  background-color: #ffffff;
  border-radius: 16rpx;
  padding: 28rpx;
  margin-bottom: 24rpx;
  box-shadow: 0 2rpx 12rpx rgba(31, 41, 51, 0.05);
}

.card-title {
  font-size: 30rpx;
  font-weight: 600;
  margin-bottom: 20rpx;
  color: #1f2933;
}

/* 表单 */
.form-item {
  display: flex;
  align-items: center;
  min-height: 96rpx;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #eef0f3;

  &:last-child {
    border-bottom: none;
  }
}

.form-item--column {
  flex-direction: column;
  align-items: stretch;
}

.form-label {
  width: 180rpx;
  flex-shrink: 0;
  font-size: 28rpx;
  color: #4a5568;
}

.form-label--required::before {
  content: '*';
  color: #e53e3e;
  margin-right: 6rpx;
}

.form-input {
  flex: 1;
  font-size: 28rpx;
  color: #1f2933;
  height: 56rpx;
  line-height: 56rpx;
}

.form-textarea {
  width: 100%;
  height: 180rpx;
  font-size: 28rpx;
  margin-top: 16rpx;
  color: #1f2933;
}

.form-placeholder {
  color: #a0aec0;
}

.form-picker {
  flex: 1;
  font-size: 28rpx;
  color: #1f2933;
}

/* 按钮 */
.btn-primary {
  background: linear-gradient(135deg, #3182ce, #2b6cb0);
  color: #ffffff;
  border-radius: 44rpx;
  height: 88rpx;
  line-height: 88rpx;
  font-size: 32rpx;
  text-align: center;
  margin-top: 40rpx;
  box-shadow: 0 8rpx 20rpx rgba(43, 108, 176, 0.25);

  &::after {
    border: none;
  }
}

.btn-primary[disabled] {
  opacity: 0.6;
}

.btn-plain {
  background-color: #ffffff;
  color: #2b6cb0;
  border: 1rpx solid #2b6cb0;
  border-radius: 44rpx;
  height: 80rpx;
  line-height: 80rpx;
  font-size: 30rpx;
  text-align: center;
  margin-top: 24rpx;

  &::after {
    border: none;
  }
}

/* 文本 */
.text-muted {
  color: #8a8f99;
  font-size: 26rpx;
}

.text-tip {
  color: #a0aec0;
  font-size: 24rpx;
}

.row-between {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
