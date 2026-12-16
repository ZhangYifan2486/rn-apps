<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDatePicker,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { propertyApi } from '../api'

const records = ref([])
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const current = ref(1)
const pageSize = 10
const total = ref(0)

const summary = reactive({
  totalCount: 0,
  activeCount: 0,
  expiringSoonCount: 0,
  expiredCount: 0,
  notStartedCount: 0,
  totalPrice: 0,
  totalUsage: 0,
  totalQuota: 0,
})

const dialogOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(emptyForm())

const formRules = {
  name: [{ required: true, whitespace: true, message: '请输入订阅名称', trigger: 'blur' }],
}

const usageRateText = computed(() => {
  if (!summary.totalQuota) return '—'
  return `${Math.round((summary.totalUsage / summary.totalQuota) * 100)}%`
})

function emptyForm() {
  return {
    name: '',
    url: '',
    price: 0,
    usageAmount: 0,
    totalAmount: 0,
    startDate: '',
    endDate: '',
    remark: '',
  }
}

function formatMoney(value) {
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(Number(value || 0))
}

function formatQty(value) {
  if (value == null) return '—'
  return new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 2 }).format(Number(value || 0))
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function isHttpUrl(value) {
  return /^https?:\/\//i.test(String(value || ''))
}

function todayString() {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function subscriptionState(row) {
  const today = todayString()
  const start = row.startDate ? String(row.startDate).slice(0, 10) : ''
  const end = row.endDate ? String(row.endDate).slice(0, 10) : ''
  if (start && today < start) return { text: '未开始', type: 'info' }
  if (end && today > end) return { text: '已过期', type: 'danger' }
  if (end) {
    const diff = Math.round(
      (new Date(`${end}T00:00:00`) - new Date(`${today}T00:00:00`)) / 86400000,
    )
    if (diff <= 7) return { text: '即将到期', type: 'warning' }
  }
  return { text: '生效中', type: 'success' }
}

function usagePercent(row) {
  const totalAmount = Number(row.totalAmount || 0)
  if (totalAmount <= 0) return 0
  return Math.min(100, Math.round((Number(row.usageAmount || 0) / totalAmount) * 100))
}

function isOverQuota(row) {
  const totalAmount = Number(row.totalAmount || 0)
  return totalAmount > 0 && Number(row.usageAmount || 0) >= totalAmount
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const [pageResult, summaryResult] = await Promise.all([
      propertyApi.subscriptionPage({
        current: page,
        size: pageSize,
        keyword: keyword.value.trim() || undefined,
      }),
      propertyApi.subscriptionSummary(),
    ])
    records.value = pageResult?.records || []
    current.value = Number(pageResult?.current || page)
    total.value = Number(pageResult?.total || 0)
    Object.assign(summary, summaryResult || {})
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function search() {
  loadPage(1)
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    name: row.name || '',
    url: row.url || '',
    price: Number(row.price || 0),
    usageAmount: Number(row.usageAmount || 0),
    totalAmount: Number(row.totalAmount || 0),
    startDate: row.startDate ? String(row.startDate).slice(0, 10) : '',
    endDate: row.endDate ? String(row.endDate).slice(0, 10) : '',
    remark: row.remark || '',
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function saveSubscription() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.startDate && form.endDate && form.endDate < form.startDate) {
    ElMessage.warning('结束日期不能早于开始日期')
    return
  }
  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      name: form.name.trim(),
      url: form.url.trim() || null,
      price: Number(form.price || 0),
      usageAmount: Number(form.usageAmount || 0),
      totalAmount: Number(form.totalAmount || 0),
      startDate: form.startDate || null,
      endDate: form.endDate || null,
      remark: form.remark.trim() || null,
    }
    if (editingId.value) {
      await propertyApi.updateSubscription(editingId.value, payload)
      ElMessage.success('订阅已更新')
      dialogOpen.value = false
      await loadPage(current.value)
    } else {
      await propertyApi.createSubscription(payload)
      ElMessage.success('订阅创建成功')
      dialogOpen.value = false
      await loadPage(1)
    }
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function deleteSubscription(row) {
  try {
    await ElMessageBox.confirm(
      `确认删除订阅“${row.name}”？删除后不可恢复。`,
      '删除订阅',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  errorMessage.value = ''
  try {
    await propertyApi.deleteSubscription(row.id)
    ElMessage.success('订阅已删除')
    const targetPage = records.value.length === 1 && current.value > 1 ? current.value - 1 : current.value
    await loadPage(targetPage)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  }
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section property-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · SUBSCRIPTIONS</span>
        <h1>订阅管理</h1>
        <p>管理虚拟订阅物的地址、价格、用量与有效期，追踪订阅额度与到期状态。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate">新增订阅</el-button>
      </div>
    </div>

    <div class="stats-row subscription-stats">
      <el-card shadow="never" class="mini-stat"><span>订阅总数</span><strong>{{ summary.totalCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>生效中</span><strong>{{ summary.activeCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>即将到期（7 天内）</span><strong>{{ summary.expiringSoonCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>已过期</span><strong>{{ summary.expiredCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>订阅总价</span><strong>{{ formatMoney(summary.totalPrice) }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel property-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>订阅清单</h2>
          <p>共 {{ summary.totalCount }} 条订阅 · 总用量 {{ formatQty(summary.totalUsage) }} / {{ formatQty(summary.totalQuota) }}（{{ usageRateText }}）</p>
        </div>
        <div class="inline-search">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索名称、地址或备注"
            @keyup.enter="search"
            @clear="search"
          />
          <el-button plain :loading="loading" @click="search">查询</el-button>
          <el-button plain :loading="loading" @click="loadPage(current)">刷新</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="property-alert"
      />

      <div class="property-table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column label="名称" min-width="170">
            <template #default="{ row }">
              <div class="subscription-name">{{ row.name }}</div>
            </template>
          </el-table-column>
          <el-table-column label="订阅地址" min-width="240">
            <template #default="{ row }">
              <template v-if="row.url">
                <a
                  v-if="isHttpUrl(row.url)"
                  :href="row.url"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="subscription-link"
                  :title="row.url"
                >{{ row.url }}</a>
                <span v-else class="subscription-url" :title="row.url">{{ row.url }}</span>
              </template>
              <template v-else>—</template>
            </template>
          </el-table-column>
          <el-table-column label="价格" width="120">
            <template #default="{ row }">
              <span class="amount-strong">{{ formatMoney(row.price) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="用量 / 总量" min-width="210">
            <template #default="{ row }">
              <div class="quota-cell">
                <span class="quota-text" :class="{ 'is-over': isOverQuota(row) }">
                  {{ formatQty(row.usageAmount) }} / {{ formatQty(row.totalAmount) }}
                  <small>（{{ usagePercent(row) }}%）</small>
                </span>
                <div class="quota-bar">
                  <span
                    :class="{ 'is-over': isOverQuota(row) }"
                    :style="{ width: `${usagePercent(row)}%` }"
                  ></span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="开始 ~ 结束日期" min-width="205">
            <template #default="{ row }">
              {{ formatDate(row.startDate) }} ~ {{ formatDate(row.endDate) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="106">
            <template #default="{ row }">
              <el-tag :type="subscriptionState(row).type" size="small">{{ subscriptionState(row).text }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="deleteSubscription(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无订阅记录" />
          </template>
        </el-table>
      </div>

      <el-pagination
        v-model:current-page="current"
        class="property-pagination"
        background
        layout="total, prev, pager, next"
        :page-size="pageSize"
        :total="total"
        :disabled="loading"
        @current-change="loadPage"
      />
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑订阅' : '新增订阅'"
      width="720px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="property-form-grid">
          <el-form-item label="订阅名称" prop="name">
            <el-input v-model="form.name" maxlength="150" show-word-limit />
          </el-form-item>
          <el-form-item label="订阅地址">
            <el-input v-model="form.url" maxlength="1000" placeholder="https://example.com/subscribe" />
          </el-form-item>
          <el-form-item label="价格（元）">
            <el-input-number v-model="form.price" :min="0" :precision="2" :step="10" controls-position="right" />
          </el-form-item>
          <el-form-item label="开始日期">
            <el-date-picker
              v-model="form.startDate"
              type="date"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              placeholder="选择开始日期"
            />
          </el-form-item>
          <el-form-item label="用量">
            <el-input-number v-model="form.usageAmount" :min="0" :precision="2" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item label="总量">
            <el-input-number v-model="form.totalAmount" :min="0" :precision="2" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item label="结束日期">
            <el-date-picker
              v-model="form.endDate"
              type="date"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              placeholder="选择结束日期"
            />
          </el-form-item>
          <el-form-item label="备注" class="property-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSubscription">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.property-page { min-width: 0; }
.heading-actions { display: flex; gap: 10px; }
.subscription-stats { grid-template-columns: repeat(5, minmax(0, 1fr)); }
.property-table-card { min-width: 0; }
.property-table-wrap { width: 100%; overflow-x: auto; }
.subscription-name { color: #23334e; font-size: 13px; font-weight: 600; }
.subscription-link { display: inline-block; max-width: 100%; overflow: hidden; color: #4f6ef7; text-overflow: ellipsis; white-space: nowrap; vertical-align: bottom; }
.subscription-link:hover { text-decoration: underline; }
.subscription-url { display: inline-block; max-width: 100%; overflow: hidden; color: #5b6b82; text-overflow: ellipsis; white-space: nowrap; vertical-align: bottom; }
.amount-strong { color: #1d7a59; font-weight: 600; font-variant-numeric: tabular-nums; }
.quota-cell { display: grid; gap: 5px; }
.quota-text { color: #46536a; font-size: 12px; font-variant-numeric: tabular-nums; }
.quota-text small { color: #5b6779; font-size: 11.5px; }
.quota-text.is-over { color: #c24141; }
.quota-bar { height: 5px; max-width: 170px; overflow: hidden; border-radius: 999px; background: #eef1f7; }
.quota-bar span { display: block; height: 100%; border-radius: 999px; background: linear-gradient(90deg, #7b92f9, #4f6ef7); }
.quota-bar span.is-over { background: linear-gradient(90deg, #f59e0b, #e04f4f); }
.property-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 20px; }
.property-form-grid :deep(.el-input-number), .property-form-grid :deep(.el-date-editor) { width: 100%; }
.property-form-span { grid-column: 1 / -1; }
.property-alert { margin-bottom: 16px; }
.property-pagination { justify-content: flex-end; margin-top: 18px; }

@media (max-width: 1100px) {
  .subscription-stats { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}

@media (max-width: 760px) {
  .subscription-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .property-form-grid { grid-template-columns: 1fr; }
  .property-form-span { grid-column: auto; }
  .property-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
  .property-page :deep(.inline-search) { flex-wrap: wrap; }
  .property-pagination { justify-content: center; }
}
</style>
