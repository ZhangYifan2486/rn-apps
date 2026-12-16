<script setup>
import { onMounted, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDatePicker,
  ElInputNumber,
  ElEmpty,
  ElMessage,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { employeeApi } from '../api'

const STATUS_TAG_TYPE = {
  '准点': 'success',
  '迟到': 'danger',
  '请假': 'warning',
  '早退': 'warning',
  '下班': 'info',
  '未退': 'primary',
}

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const errorMessage = ref('')

const searchDate = ref(null)
const searchStaffId = ref(null)

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.statusPage({
      current: page,
      size: pageSize,
      date: searchDate.value || undefined,
      staffId: searchStaffId.value ?? undefined,
    })
    records.value = result?.records || []
    current.value = Number(result?.current || page)
    total.value = Number(result?.total || 0)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetSearch() {
  searchDate.value = null
  searchStaffId.value = null
  loadPage(1)
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function refresh() {
  loadPage(1)
  ElMessage.success('状态已刷新')
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">EMPLOYEE STATUS</span>
        <h1>员工状态</h1>
        <p>实时计算：当前时间在已批准请假时段内 → 请假；否则按考勤记录推算：上班时间前打卡 → 准点，晚于上班时间 → 迟到；已打下班卡且早于下班时间 → 早退，否则 → 下班；过下班时间未打下班卡 → 未退。上下班时间取字典管理配置（默认 08:00 / 17:00）。</p>
      </div>
      <el-button type="primary" plain @click="refresh">刷新今日状态</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>员工总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页人数</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>状态判定</span><strong>字典配置时间</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>当日状态看板</h2>
          <p>状态规则：当前时间处于已批准请假时段 → 请假；无有效打卡 → 迟到；上班打卡晚于上班时间 → 迟到；下班打卡早于下班时间 → 早退；已打下班卡 → 下班；过下班时间未打下班卡 → 未退；其余在岗 → 准点。</p>
        </div>
        <div class="inline-search">
          <el-date-picker v-model="searchDate" type="date" value-format="YYYY-MM-DD" placeholder="状态日期（默认今天）" />
          <el-input-number v-model="searchStaffId" :min="1" controls-position="right" placeholder="职员 ID" />
          <el-button type="primary" plain @click="loadPage(1)">查询</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="nfc-alert"
      />

      <div class="table-wrap">
        <el-table height="100%" :data="records" row-key="staffId" stripe v-loading="loading">
          <el-table-column prop="staffId" label="职员 ID" width="90" />
          <el-table-column prop="staffName" label="姓名" min-width="110">
            <template #default="{ row }">{{ row.staffName || '未命名' }}</template>
          </el-table-column>
          <el-table-column prop="dept" label="部门" min-width="120">
            <template #default="{ row }">{{ row.dept || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态日期" width="110">
            <template #default="{ row }">{{ formatDate(row.date) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="STATUS_TAG_TYPE[row.status] || 'info'">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="上班打卡" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.checkIn) }}</template>
          </el-table-column>
          <el-table-column label="下班打卡" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.checkOut) }}</template>
          </el-table-column>
          <el-table-column prop="detail" label="状态说明" min-width="220">
            <template #default="{ row }">{{ row.detail || '—' }}</template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无员工状态数据" />
          </template>
        </el-table>
      </div>

      <el-pagination
        v-model:current-page="current"
        class="role-pagination"
        background
        layout="total, prev, pager, next"
        :page-size="pageSize"
        :total="total"
        :disabled="loading"
        @current-change="loadPage"
      />
    </el-card>
  </section>
</template>
