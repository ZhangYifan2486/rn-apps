<template>
  <text class="vi-status-tag" :class="`vi-status-tag--${theme}`">{{ text }}</text>
</template>

<script setup>
import { computed } from 'vue'
import { APPLY_STATUS_TEXT, APPLY_STATUS_THEME } from '@/config/index.js'

const props = defineProps({
  // 申请状态值，也可以通过 label 直接传入文案
  status: {
    type: [Number, String],
    default: '',
  },
  label: {
    type: String,
    default: '',
  },
})

const text = computed(() => props.label || APPLY_STATUS_TEXT[props.status] || '未知状态')
const theme = computed(() => APPLY_STATUS_THEME[props.status] || 'info')
</script>

<style lang="scss" scoped>
.vi-status-tag {
  display: inline-block;
  padding: 4rpx 16rpx;
  border-radius: 8rpx;
  font-size: 24rpx;
  line-height: 1.5;
}

.vi-status-tag--warning {
  color: #b7791f;
  background-color: #fefcbf;
}

.vi-status-tag--success {
  color: #2f855a;
  background-color: #c6f6d5;
}

.vi-status-tag--error {
  color: #c53030;
  background-color: #fed7d7;
}

.vi-status-tag--info {
  color: #4a5568;
  background-color: #e2e8f0;
}
</style>
