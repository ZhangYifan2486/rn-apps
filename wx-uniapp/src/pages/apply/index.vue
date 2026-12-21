<template>
  <view class="page">
    <view v-if="!isLogin" class="card">
      <view class="card-title">来访申请</view>
      <view class="text-tip">微信登录后填写访客信息，无需授权手机号。</view>
      <button class="btn-primary" :loading="logging" :disabled="logging" @click="login">微信一键登录</button>
    </view>
    <block v-else>
      <view class="card">
        <view class="card-title">访客信息</view>

        <view class="form-item">
          <text class="form-label form-label--required">姓名</text>
          <input
            class="form-input"
            v-model="form.visitorName"
            placeholder="请输入真实姓名"
            placeholder-class="form-placeholder"
            maxlength="20"
          />
        </view>

        <view class="form-item">
          <text class="form-label form-label--required">手机号</text>
          <input
            class="form-input"
            v-model="form.phone"
            type="number"
            placeholder="用于接收审批通知"
            placeholder-class="form-placeholder"
            maxlength="11"
          />
        </view>

        <view class="form-item">
          <text class="form-label form-label--required">身份证号</text>
          <input
            class="form-input"
            v-model="form.idCard"
            placeholder="18 位身份证号码"
            placeholder-class="form-placeholder"
            maxlength="18"
          />
        </view>

        <view class="form-item">
          <text class="form-label form-label--required">来访单位</text>
          <input
            class="form-input"
            v-model="form.company"
            placeholder="请输入来访单位名称"
            placeholder-class="form-placeholder"
            maxlength="50"
          />
        </view>

        <view class="form-item">
          <text class="form-label">车牌号</text>
          <input
            class="form-input"
            v-model="form.carNumber"
            placeholder="自驾来访请填写，如 粤A12345"
            placeholder-class="form-placeholder"
            maxlength="8"
            @blur="onCarNumberBlur"
          />
        </view>

        <view class="form-item">
          <text class="form-label">是否带电脑</text>
          <view class="form-switch-wrap">
            <switch :checked="form.hasComputer" color="#2b6cb0" @change="onComputerChange" />
          </view>
        </view>
      </view>

      <view class="card">
        <view class="card-title">来访安排</view>

        <view class="form-item">
          <text class="form-label form-label--required">对接人</text>
          <input class="form-input" v-model="contactName" placeholder="输入对接人完整姓名"
            @input="resetContact" confirm-type="search" @confirm="searchContact" />
          <button size="mini" :loading="searching" @click="searchContact">查找</button>
        </view>
        <view v-if="staffList.length" class="form-item">
          <text class="form-label">确认对接人</text>
          <picker class="form-picker" mode="selector" :range="staffList" range-key="label"
            :value="staffIndex" @change="onStaffChange">
            <view>{{ staffName || '存在同名员工，请选择部门' }}</view>
          </picker>
        </view>

        <view class="form-item">
          <text class="form-label">来访地点</text>
          <input
            class="form-input"
            v-model="form.workLocation"
            placeholder="如：A 栋 3 楼会议室"
            placeholder-class="form-placeholder"
            maxlength="50"
          />
        </view>

        <view class="form-item">
          <text class="form-label form-label--required">来访时间</text>
          <view class="time-group">
            <picker mode="date" :value="form.startDate" :start="today" @change="onStartDateChange">
              <view :class="form.startDate ? '' : 'form-placeholder'">{{ form.startDate || '开始日期' }}</view>
            </picker>
            <picker mode="time" :value="form.startTime" @change="onStartTimeChange">
              <view :class="form.startTime ? '' : 'form-placeholder'">{{ form.startTime || '时间' }}</view>
            </picker>
          </view>
        </view>

        <view class="form-item">
          <text class="form-label form-label--required">结束时间</text>
          <view class="time-group">
            <picker mode="date" :value="form.endDate" :start="form.startDate || today" @change="onEndDateChange">
              <view :class="form.endDate ? '' : 'form-placeholder'">{{ form.endDate || '结束日期' }}</view>
            </picker>
            <picker mode="time" :value="form.endTime" @change="onEndTimeChange">
              <view :class="form.endTime ? '' : 'form-placeholder'">{{ form.endTime || '时间' }}</view>
            </picker>
          </view>
        </view>

        <view class="form-item form-item--column">
          <view class="row-between" style="width: 100%">
            <text class="form-label form-label--required">来访事务</text>
            <text class="text-tip">{{ form.matter.length }}/200</text>
          </view>
          <textarea
            class="form-textarea"
            v-model="form.matter"
            placeholder="请描述本次来访要办理的事情"
            placeholder-class="form-placeholder"
            maxlength="200"
          />
        </view>
      </view>

      <view class="notice">提交后申请将推送至对接人审批，审批结果可在「我的申请」中查看。</view>

      <button class="btn-primary" :disabled="submitting" @click="handleSubmit">
        {{ submitting ? '提交中...' : '提交申请' }}
      </button>
    </block>
  </view>
</template>

<script setup>
import { reactive, ref, computed, watch } from 'vue'
import { submitVisitForm, findContacts } from '@/api/visitor.js'
import { isLogin, login, logging, profile, saveProfile } from '@/utils/visitorSession.js'
import { isPhone, isIdCard, isCarNumber, validateModel } from '@/utils/validate.js'
import { storage } from '@/utils/storage.js'
import { REFRESH_KEY } from '@/config/index.js'

const today = formatDate(new Date())
const staffList = ref([])
const staffIndex = ref(-1)
const submitting = ref(false)

function initialForm() {
  return {
    visitorName: '',
    phone: '',
    idCard: '',
    company: '',
    // 车牌号（选填，自驾来访时填写）
    carNumber: '',
    // 是否携带电脑（默认不带）
    hasComputer: false,
    // 来访地点
    workLocation: '',
    startDate: '',
    startTime: '09:00',
    endDate: '',
    endTime: '18:00',
    matter: '',
  }
}
const form = reactive(initialForm())
const contactName = ref('')
const searching = ref(false)
const staffName = computed(() => staffList.value[staffIndex.value]?.label || '')

function resetContact() {
  staffIndex.value = -1
  staffList.value = []
}

function clearForm() {
  Object.assign(form, initialForm())
  contactName.value = ''
  resetContact()
}

watch([isLogin, profile], ([loggedIn, visitor]) => {
  if (!loggedIn) return clearForm()
  if (!form.visitorName) form.visitorName = visitor.name || ''
  if (!form.phone) form.phone = visitor.phone || ''
}, { immediate: true })

async function searchContact() {
  const name = contactName.value.trim()
  if (!name) return toast('请输入对接人完整姓名')
  if (searching.value) return
  searching.value = true
  resetContact()
  try {
    const matches = await findContacts(name)
    if (name !== contactName.value.trim() || !isLogin.value) return
    staffList.value = matches.map(item => ({
      ...item, label: item.name + (item.dept ? ' · ' + item.dept : '')
    }))
    if (!matches.length) toast('未找到对接人，请核对姓名')
    if (matches.length === 1) staffIndex.value = 0
  } catch {
    resetContact()
  } finally {
    searching.value = false
  }
}

function formatDate(date) {
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function onStaffChange(e) {
  staffIndex.value = Number(e.detail.value)
}

// 失焦时统一为车牌规范格式（车牌不区分大小写）
function onCarNumberBlur() {
  form.carNumber = form.carNumber.trim().toUpperCase()
}

function onComputerChange(e) {
  form.hasComputer = e.detail.value
}

function onStartDateChange(e) {
  form.startDate = e.detail.value
  if (form.endDate && form.endDate < form.startDate) form.endDate = form.startDate
}

function onStartTimeChange(e) {
  form.startTime = e.detail.value
}

function onEndDateChange(e) {
  form.endDate = e.detail.value
}

function onEndTimeChange(e) {
  form.endTime = e.detail.value
}

const HAVE_COMPUTER = { YES: '1', NO: '0' }

// 后端以 LocalDateTime 接收厂区本地时间
function toLocalDateTime(date, time) {
  return `${date}T${time}:00`
}

// 表单字段 → /api/visit-form 请求参数
function buildPayload() {
  const staff = staffIndex.value > -1 ? staffList.value[staffIndex.value] : {}
  return {
    name: form.visitorName.trim(),
    phone: form.phone.trim(),
    idNumber: form.idCard.trim().toUpperCase(),
    doWhat: form.matter.trim(),
    startTime: toLocalDateTime(form.startDate, form.startTime),
    endTime: toLocalDateTime(form.endDate, form.endTime),
    fromCompany: form.company.trim(),
    haveComputer: form.hasComputer ? HAVE_COMPUTER.YES : HAVE_COMPUTER.NO,
    car: form.carNumber.trim().toUpperCase(),
    workLocation: form.workLocation.trim(),
    visitEmployer: staff.id,
  }
}

function validate() {
  const rules = [
    { field: 'visitorName', label: '姓名', required: true },
    { field: 'phone', label: '手机号', required: true, validator: isPhone, message: '手机号格式不正确' },
    { field: 'idCard', label: '身份证号', required: true, validator: isIdCard, message: '身份证号格式不正确' },
    { field: 'company', label: '来访单位', required: true },
    { field: 'carNumber', label: '车牌号', validator: isCarNumber, message: '车牌号格式不正确' },
    { field: 'matter', label: '来访事务', required: true },
  ]
  const result = validateModel(form, rules)
  if (!result.valid) return result

  if (staffIndex.value < 0) {
    return { valid: false, message: '请查找并确认厂区对接人' }
  }
  if (!form.startDate) {
    return { valid: false, message: '请选择来访开始时间' }
  }
  if (!form.endDate) {
    return { valid: false, message: '请选择来访结束时间' }
  }
  const start = new Date(`${form.startDate} ${form.startTime}:00`.replace(/-/g, '/'))
  const end = new Date(`${form.endDate} ${form.endTime}:00`.replace(/-/g, '/'))
  if (end.getTime() <= start.getTime()) {
    return { valid: false, message: '结束时间必须晚于开始时间' }
  }
  if (start.getTime() < Date.now() - 60 * 1000) {
    return { valid: false, message: '来访开始时间不能早于当前时间' }
  }
  return { valid: true }
}

function toast(title) {
  uni.showToast({ title, icon: 'none' })
}

async function handleSubmit() {
  if (submitting.value) return
  const result = validate()
  if (!result.valid) {
    toast(result.message)
    return
  }

  submitting.value = true
  try {
    const payload = buildPayload()
    await submitVisitForm(payload)
    const { name, phone } = payload
    clearForm()
    saveProfile({ ...profile.value, name, phone })
    storage.set(REFRESH_KEY, true)
    uni.showToast({ title: '提交成功，等待审批', icon: 'success' })
    setTimeout(() => {
      submitting.value = false
      uni.navigateTo({ url: '/pages/apply/list' })
    }, 1200)
  } catch {
    submitting.value = false
  }
}
</script>

<style lang="scss" scoped>
.form-switch-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.time-group {
  flex: 1;
  display: flex;
  justify-content: space-between;
  font-size: 28rpx;
}

.notice {
  font-size: 24rpx;
  color: #a0aec0;
  padding: 8rpx 12rpx 0;
  line-height: 1.7;
}
</style>
