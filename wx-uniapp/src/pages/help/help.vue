<template>
  <view class="page">
    <view class="card">
      <view class="card-title">来访须知</view>
      <view class="help-item" v-for="(item, index) in noticeList" :key="index">
        <view class="help-index">{{ index + 1 }}</view>
        <view class="help-text">{{ item }}</view>
      </view>
    </view>

    <view class="card">
      <view class="card-title">NFC 访客卡使用说明</view>
      <view class="help-item" v-for="(item, index) in cardList" :key="index">
        <view class="help-index help-index--green">{{ index + 1 }}</view>
        <view class="help-text">{{ item }}</view>
      </view>
    </view>

    <view class="card">
      <view class="card-title">常见问题</view>
      <view v-for="(faq, index) in faqList" :key="index" class="faq">
        <view class="faq-q" @click="toggle(index)">
          <text class="faq-q-text">{{ faq.q }}</text>
          <text class="faq-arrow">{{ openIndex === index ? '−' : '+' }}</text>
        </view>
        <view v-if="openIndex === index" class="faq-a">{{ faq.a }}</view>
      </view>
    </view>

    <view class="footer-tip">厂区访客NFC智能终端系统 · 访客端 v{{ version }}</view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { APP_VERSION } from '@/config/index.js'

const version = APP_VERSION
const openIndex = ref(-1)

// 本地文案（后端帮助内容接口待接入）
const noticeList = ref([
  '请如实填写姓名、手机号、身份证号等信息，信息有误将无法通过审批。',
  '来访申请需提前提交，等待厂区对接人审批通过后方可来访。',
  '请按申请的时间段来访，超出有效期将无法刷卡通行。',
  '进入厂区请遵守厂区安全管理规定，听从现场人员引导。',
])

const cardList = ref([
  '审批通过后，请到厂区门卫处领取 NFC 访客卡。',
  '进出大门、食堂就餐时，将卡片靠近读卡区域即可刷卡。',
  '卡片已写入有效期限，仅在有效期内可正常通行。',
  '请妥善保管卡片，离场时归还至门卫处，遗失需及时告知对接人。',
])

const faqList = ref([
  {
    q: '提交申请后多久能审批通过？',
    a: '审批由厂区对接人员处理，通常在工作时间内较快完成，请耐心等待并在「我的申请」中查看进度。',
  },
  {
    q: '申请被驳回怎么办？',
    a: '可在申请详情中查看驳回原因，修改信息后重新提交，或直接联系对接人确认。',
  },
  {
    q: '刷卡没有反应怎么办？',
    a: '请确认是否已超过申请的有效期，或将卡片重新靠近读卡区域；仍无法使用请联系对接人或门卫协助。',
  },
  {
    q: '手机需要开启蓝牙或定位吗？',
    a: '不需要。访客小程序仅用于提交申请与查询进度，刷卡由 NFC 卡片完成，无需手机参与。',
  },
])

const toggle = (index) => {
  openIndex.value = openIndex.value === index ? -1 : index
}

// TODO 待接入：后端帮助内容接口（原占位接口为杜撰，已移除）
</script>

<style lang="scss" scoped>
.help-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 20rpx;

  &:last-child {
    margin-bottom: 0;
  }
}

.help-index {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  background-color: #ebf4ff;
  color: #2b6cb0;
  font-size: 24rpx;
  text-align: center;
  line-height: 40rpx;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.help-index--green {
  background-color: #e6fffa;
  color: #2f855a;
}

.help-text {
  flex: 1;
  font-size: 26rpx;
  color: #4a5568;
  line-height: 1.7;
}

.faq {
  border-bottom: 1rpx solid #eef0f3;

  &:last-child {
    border-bottom: none;
  }
}

.faq-q {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24rpx 0;
}

.faq-q-text {
  flex: 1;
  font-size: 28rpx;
  color: #1f2933;
}

.faq-arrow {
  color: #a0aec0;
  font-size: 34rpx;
  margin-left: 20rpx;
}

.faq-a {
  font-size: 26rpx;
  color: #718096;
  line-height: 1.7;
  padding: 0 0 24rpx;
}

.footer-tip {
  text-align: center;
  font-size: 24rpx;
  color: #cbd5e0;
  padding: 20rpx 0 40rpx;
}
</style>
