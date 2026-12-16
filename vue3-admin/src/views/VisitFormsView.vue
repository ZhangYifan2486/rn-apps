<script setup>
import { onMounted, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElEmpty,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { visitFormApi } from '../api'

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchStatus = ref('')
const searchVisitorId = ref('')
const searchEmployerId = ref('')
const loading = ref(false)
const auditingId = ref(null)
const detailLoading = ref(false)
const detailOpen = ref(false)
const detail = ref(null)
const showSensitive = ref(false)
const errorMessage = ref('')

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const visitorId = searchVisitorId.value.trim()
    if (visitorId && (!/^\d+$/.test(visitorId) || Number(visitorId) <= 0)) {
      errorMessage.value = '访客 ID 必须是正整数'
      return
    }
    const result = await visitFormApi.page({
      current: page,
      size: pageSize,
      status: searchStatus.value || undefined,
      visitorId: visitorId ? Number(visitorId) : undefined,
      visitEmployer: searchEmployerId.value.trim() || undefined,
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

function statusType(status) {
  if (status === '已通过') return 'success'
  if (status === '已拒绝') return 'danger'
  return 'warning'
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function maskPhone(value) {
  if (!value) return '—'
  return value.length > 7 ? `${value.slice(0, 3)}****${value.slice(-4)}` : value
}

function maskIdNumber(value) {
  if (!value) return '—'
  return value.length > 8 ? `${value.slice(0, 4)}**********${value.slice(-4)}` : value
}

function computerLabel(value) {
  if (value === '1' || value === 1) return '携带'
  if (value === '0' || value === 0) return '不携带'
  return '未填写'
}

async function openDetail(row) {
  detailLoading.value = true
  detail.value = null
  showSensitive.value = false
  detailOpen.value = true
  try {
    detail.value = await visitFormApi.get(row.id)
  } catch (error) {
    errorMessage.value = error.message
    detailOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

async function audit(row, status) {
  try {
    await ElMessageBox.confirm(
      `确定将申请单 #${row.id} 标记为“${status}”吗？此操作不能撤销。`,
      `${status}申请单`,
      {
        confirmButtonText: '确认',
        cancelButtonText: '取消',
        type: status === '已通过' ? 'success' : 'warning',
      },
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }

  auditingId.value = row.id
  errorMessage.value = ''
  try {
    await visitFormApi.audit(row.id, status)
    ElMessage.success(`申请单 #${row.id} 已${status}`)
    await loadPage(current.value)
    if (detail.value?.id === row.id) {
      detail.value = await visitFormApi.get(row.id)
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    auditingId.value = null
  }
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">VISITOR APPLICATIONS</span>
        <h1>申请单管理</h1>
        <p>查看访客来访申请并处理待审批单据；已审批申请不可重复操作。</p>
      </div>
    </div>

    <el-card shadow="never" class="panel application-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>访客申请单</h2>
          <p>手机号和证件号在列表中默认脱敏显示。</p>
        </div>
        <div class="inline-search application-search">
          <el-select v-model="searchStatus" clearable placeholder="全部状态" @change="loadPage(1)">
            <el-option label="待审批" value="待审批" />
            <el-option label="已通过" value="已通过" />
            <el-option label="已拒绝" value="已拒绝" />
          </el-select>
          <el-input
            v-model="searchVisitorId"
            clearable
            placeholder="访客 ID"
            @keyup.enter="loadPage(1)"
          />
          <el-input
            v-model="searchEmployerId"
            clearable
            placeholder="被访职员 ID"
            @keyup.enter="loadPage(1)"
          />
          <el-button type="primary" plain @click="loadPage(1)">筛选</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="application-alert"
      />

      <div class="application-table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="单号" width="82" />
          <el-table-column prop="visitorId" label="访客 ID" width="90" />
          <el-table-column label="联系电话" min-width="130">
            <template #default="{ row }">{{ maskPhone(row.phone) }}</template>
          </el-table-column>
          <el-table-column label="来访事由" min-width="170" show-overflow-tooltip>
            <template #default="{ row }">{{ row.doWhat || '—' }}</template>
          </el-table-column>
          <el-table-column label="被访职员 ID" min-width="120">
            <template #default="{ row }">{{ row.visitEmployer || '—' }}</template>
          </el-table-column>
          <el-table-column label="来访时间" min-width="230">
            <template #default="{ row }">
              {{ formatDateTime(row.startTime) }}<br />至 {{ formatDateTime(row.endTime) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)">{{ row.status || '未知' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <template v-if="row.status === '待审批'">
                <el-button
                  link
                  type="success"
                  :loading="auditingId === row.id"
                  @click="audit(row, '已通过')"
                >通过</el-button>
                <el-button
                  link
                  type="danger"
                  :loading="auditingId === row.id"
                  @click="audit(row, '已拒绝')"
                >拒绝</el-button>
              </template>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无申请单" />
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

    <el-dialog v-model="detailOpen" title="申请单详情" width="760px" destroy-on-close>
      <el-empty v-if="detailLoading" description="正在加载申请单..." />
      <el-descriptions v-else-if="detail" :column="2" border>
        <el-descriptions-item label="申请单号">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(detail.status)">{{ detail.status }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="访客 ID">{{ detail.visitorId }}</el-descriptions-item>
        <el-descriptions-item label="来访单位">{{ detail.fromCompany || '—' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">
          {{ showSensitive ? (detail.phone || '—') : maskPhone(detail.phone) }}
        </el-descriptions-item>
        <el-descriptions-item label="身份证号">
          {{ showSensitive ? (detail.idNumber || '—') : maskIdNumber(detail.idNumber) }}
        </el-descriptions-item>
        <el-descriptions-item label="来访事由" :span="2">{{ detail.doWhat || '—' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ formatDateTime(detail.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ formatDateTime(detail.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="被访职员 ID">{{ detail.visitEmployer || '—' }}</el-descriptions-item>
        <el-descriptions-item label="工作地点">{{ detail.workLocation || '—' }}</el-descriptions-item>
        <el-descriptions-item label="携带电脑">{{ computerLabel(detail.haveComputer) }}</el-descriptions-item>
        <el-descriptions-item label="车牌号">{{ detail.car || '—' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button link type="primary" @click="showSensitive = !showSensitive">
          {{ showSensitive ? '隐藏敏感信息' : '查看完整联系方式/证件号' }}
        </el-button>
        <el-button @click="detailOpen = false">关闭</el-button>
        <template v-if="detail?.status === '待审批'">
          <el-button type="danger" plain @click="audit(detail, '已拒绝')">拒绝</el-button>
          <el-button type="success" @click="audit(detail, '已通过')">通过</el-button>
        </template>
      </template>
    </el-dialog>
  </section>
</template>
