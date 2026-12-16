<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDatePicker,
  ElEmpty,
  ElInput,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTabPane,
  ElTag,
} from 'element-plus'
import { dictApi, propertyApi } from '../api'

const FUND_LOG_FILTER_DICT_KEY = 'property_fund_log_filters'
const FUND_LOG_FILTER_DICT_LABEL = '资金流水筛选项'

const route = useRoute()
const activeType = ref('fund')
const savedFundFilterDictId = ref(null)
const records = ref([])
const fundOptions = ref([])
const fundCategoryOptions = ref([])
const assetOptions = ref([])
const staffOptions = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const errorMessage = ref('')
const filters = reactive({
  fundId: null,
  assetId: null,
  action: '',
  category: '',
  categoryId: null,
  responsibleStaffId: null,
  location: '',
  recipient: '',
  keyword: '',
  dateRange: [],
})

const assetCategories = computed(() => [...new Set(
  assetOptions.value.map((asset) => asset.category).filter(Boolean),
)].sort())

function firstQueryValue(value) {
  return Array.isArray(value) ? value[0] : value
}

function flattenAssets(nodes, depth = 0, rows = []) {
  for (const node of nodes || []) {
    rows.push({
      id: node.id,
      name: node.name,
      category: node.category,
      depth,
    })
    flattenAssets(node.children, depth + 1, rows)
  }
  return rows
}

function dateRangeParams() {
  const [startAt, endAt] = filters.dateRange || []
  return {
    startAt: startAt || undefined,
    endAt: endAt || undefined,
  }
}

function logParams() {
  const params = {
    current: current.value,
    size: pageSize,
    action: filters.action || undefined,
    ...dateRangeParams(),
  }
  if (activeType.value === 'fund') {
    Object.assign(params, {
      fundId: filters.fundId || undefined,
      categoryId: filters.categoryId || undefined,
      responsibleStaffId: filters.responsibleStaffId || undefined,
      location: filters.location.trim() || undefined,
      recipient: filters.recipient.trim() || undefined,
      keyword: filters.keyword.trim() || undefined,
    })
  } else {
    Object.assign(params, {
      assetId: filters.assetId || undefined,
      category: filters.category || undefined,
    })
  }
  return params
}

async function loadOptions() {
  try {
    const [funds, categories, tree, staff] = await Promise.all([
      propertyApi.fundOptions(),
      propertyApi.categories(),
      propertyApi.assets(),
      propertyApi.staffOptions(),
    ])
    fundOptions.value = funds || []
    fundCategoryOptions.value = categories || []
    assetOptions.value = flattenAssets(tree || [])
    staffOptions.value = staff || []
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadLogs(page = current.value) {
  current.value = page
  loading.value = true
  errorMessage.value = ''
  try {
    const result = activeType.value === 'fund'
      ? await propertyApi.fundLogPage(logParams())
      : await propertyApi.assetLogPage(logParams())
    records.value = result?.records || []
    current.value = Number(result?.current || page)
    total.value = Number(result?.total || 0)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function fundFilterSnapshot() {
  const [startAt, endAt] = filters.dateRange || []
  return {
    fundId: filters.fundId ?? '',
    action: filters.action || '',
    categoryId: filters.categoryId ?? '',
    responsibleStaffId: filters.responsibleStaffId ?? '',
    location: (filters.location || '').trim(),
    recipient: (filters.recipient || '').trim(),
    keyword: (filters.keyword || '').trim(),
    startAt: startAt || '',
    endAt: endAt || '',
  }
}

function parseSavedId(value) {
  if (value === '' || value == null) return null
  const numeric = Number(value)
  return Number.isFinite(numeric) ? numeric : null
}

function applyFundFilterSnapshot(snapshot) {
  filters.fundId = parseSavedId(snapshot.fundId)
  filters.action = snapshot.action || ''
  filters.categoryId = parseSavedId(snapshot.categoryId)
  filters.responsibleStaffId = parseSavedId(snapshot.responsibleStaffId)
  filters.location = snapshot.location || ''
  filters.recipient = snapshot.recipient || ''
  filters.keyword = snapshot.keyword || ''
  filters.dateRange = snapshot.startAt && snapshot.endAt ? [snapshot.startAt, snapshot.endAt] : []
}

async function findFundFilterDict() {
  const page = await dictApi.page({ current: 1, size: 20, keyword: FUND_LOG_FILTER_DICT_KEY })
  return (page?.records || []).find((item) => item.dictKey === FUND_LOG_FILTER_DICT_KEY) || null
}

async function loadSavedFundFilters() {
  try {
    const record = await findFundFilterDict()
    if (!record) return
    savedFundFilterDictId.value = record.id
    const snapshot = JSON.parse(record.dictValue || '{}')
    if (snapshot && typeof snapshot === 'object' && !Array.isArray(snapshot)) {
      applyFundFilterSnapshot(snapshot)
    }
  } catch (error) {
    console.warn('读取资金流水筛选条件失败', error)
  }
}

async function saveFundFilters() {
  if (activeType.value !== 'fund') return
  const payload = {
    dictKey: FUND_LOG_FILTER_DICT_KEY,
    dictValue: JSON.stringify(fundFilterSnapshot()),
    valueType: 'OBJECT',
    label: FUND_LOG_FILTER_DICT_LABEL,
    remark: '财产流水页面资金流水最近一次筛选条件，点击筛选或重置时自动保存',
  }
  try {
    if (!savedFundFilterDictId.value) {
      const existing = await findFundFilterDict()
      savedFundFilterDictId.value = existing?.id ?? null
    }
    let saved
    if (savedFundFilterDictId.value) {
      saved = await dictApi.update(savedFundFilterDictId.value, payload).catch(async () => {
        const existing = await findFundFilterDict()
        if (existing) return dictApi.update(existing.id, payload)
        return dictApi.create(payload)
      })
    } else {
      saved = await dictApi.create(payload)
    }
    if (saved?.id) savedFundFilterDictId.value = saved.id
  } catch (error) {
    ElMessage.warning(error?.message || '资金流水筛选条件保存失败')
  }
}

function searchLogs() {
  saveFundFilters()
  loadLogs(1)
}

function resetFilters() {
  Object.assign(filters, {
    fundId: null,
    assetId: null,
    action: '',
    category: '',
    categoryId: null,
    responsibleStaffId: null,
    location: '',
    recipient: '',
    keyword: '',
    dateRange: [],
  })
  saveFundFilters()
  loadLogs(1)
}

function onTabChange() {
  filters.category = ''
  filters.categoryId = null
  filters.action = ''
  filters.dateRange = []
  loadLogs(1)
}

function formatMoney(value) {
  if (value == null) return '—'
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(Number(value))
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

function actionText(action) {
  return ({
    CREATE: '登记',
    PURCHASE: '购入',
    UPDATE: '编辑',
    INCREASE: '增加',
    DECREASE: '扣减',
    CONSUME: '消耗',
    ARCHIVE: '归档',
  })[action] || action || '—'
}

function actionType(action) {
  return action === 'INCREASE' || action === 'PURCHASE'
    ? 'success'
    : action === 'DECREASE' || action === 'CONSUME'
      ? 'warning'
      : action === 'ARCHIVE'
        ? 'info'
        : ''
}

function staffLabel(id) {
  if (id == null) return '—'
  return staffOptions.value.find((staff) => staff.id === id)?.name || '—'
}

function proofImageUrl(value) {
  if (typeof value !== 'string') return ''
  if (/^https?:\/\//i.test(value)) return value
  if (value.startsWith('/public/')) {
    const baseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin
    return `${new URL(baseUrl, window.location.origin).origin}${value}`
  }
  return ''
}

function syncRouteQuery() {
  const type = route.query.type
  const fundId = route.query.fundId
  const assetId = route.query.assetId
  activeType.value = type === 'asset' ? 'asset' : 'fund'
  if (fundId) {
    filters.fundId = Number(firstQueryValue(fundId))
  }
  filters.assetId = assetId ? Number(firstQueryValue(assetId)) : null
}

async function initialize() {
  activeType.value = route.query.type === 'asset' ? 'asset' : 'fund'
  const tasks = [loadOptions()]
  if (activeType.value === 'fund') tasks.push(loadSavedFundFilters())
  await Promise.all(tasks)
  syncRouteQuery()
  await loadLogs(1)
}

watch(
  () => [route.query.type, route.query.fundId, route.query.assetId],
  () => {
    syncRouteQuery()
    if (!route.query.fundId) filters.fundId = null
    loadLogs(1)
  },
)

onMounted(initialize)
</script>

<template>
  <section class="page-section property-logs-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · AUDIT TRAIL</span>
        <h1>财产流水</h1>
        <p>集中查询资金变动与资产生命周期操作记录。</p>
      </div>
      <el-button plain :loading="loading" @click="loadLogs()">刷新</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>符合条件的流水</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>日志范围</span><strong>{{ activeType === 'fund' ? '资金账户' : '资产' }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel property-logs-card">
      <el-tabs v-model="activeType" class="property-log-tabs" @tab-change="onTabChange">
        <el-tab-pane label="资金流水" name="fund" />
        <el-tab-pane label="资产流水" name="asset" />
      </el-tabs>

      <div class="log-filters">
        <el-select v-if="activeType === 'fund'" v-model="filters.fundId" clearable filterable placeholder="全部资金账户">
          <el-option v-for="fund in fundOptions" :key="fund.id" :label="fund.name" :value="fund.id" />
        </el-select>
        <el-select v-else v-model="filters.assetId" clearable filterable placeholder="全部资产">
          <el-option
            v-for="asset in assetOptions"
            :key="asset.id"
            :label="`${'　'.repeat(asset.depth)}${asset.name}`"
            :value="asset.id"
          />
        </el-select>

        <el-select v-model="filters.action" clearable placeholder="全部操作">
          <template v-if="activeType === 'fund'">
            <el-option label="开户" value="CREATE" />
            <el-option label="编辑" value="UPDATE" />
            <el-option label="增加" value="INCREASE" />
            <el-option label="扣减" value="DECREASE" />
            <el-option label="归档" value="ARCHIVE" />
          </template>
          <template v-else>
            <el-option label="登记" value="CREATE" />
            <el-option label="购入" value="PURCHASE" />
            <el-option label="编辑" value="UPDATE" />
            <el-option label="消耗" value="CONSUME" />
            <el-option label="归档" value="ARCHIVE" />
          </template>
        </el-select>

        <el-select
          v-if="activeType === 'fund'"
          v-model="filters.categoryId"
          filterable
          clearable
          placeholder="全部分类"
        >
          <el-option
            v-for="category in fundCategoryOptions"
            :key="category.id"
            :label="`${category.name}${category.status === 'INACTIVE' ? '（已停用）' : ''}`"
            :value="category.id"
          />
        </el-select>
        <el-select
          v-else
          v-model="filters.category"
          filterable
          allow-create
          default-first-option
          clearable
          placeholder="全部资产分类"
        >
          <el-option v-for="category in assetCategories" :key="category" :label="category" :value="category" />
        </el-select>

        <el-select
          v-if="activeType === 'fund'"
          v-model="filters.responsibleStaffId"
          clearable
          filterable
          placeholder="全部负责人"
        >
          <el-option
            v-for="staff in staffOptions"
            :key="staff.id"
            :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
            :value="staff.id"
          />
        </el-select>

        <el-input v-if="activeType === 'fund'" v-model="filters.location" clearable placeholder="地点" />
        <el-select
          v-if="activeType === 'fund'"
          v-model="filters.recipient"
          filterable
          allow-create
          default-first-option
          clearable
          placeholder="收款方"
        >
          <el-option v-for="recipient in ['供应商', '员工', '客户', '其他']" :key="recipient" :label="recipient" :value="recipient" />
        </el-select>
        <el-input v-if="activeType === 'fund'" v-model="filters.keyword" clearable placeholder="备注/地点/收款方" />

        <el-date-picker
          v-model="filters.dateRange"
          type="datetimerange"
          clearable
          value-format="YYYY-MM-DDTHH:mm:ss"
          format="YYYY-MM-DD HH:mm"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
        />
        <div class="filter-actions">
          <el-button type="primary" @click="searchLogs">筛选</el-button>
          <el-button plain @click="resetFilters">重置</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="property-log-alert"
      />

      <div class="property-log-table-wrap">
        <el-table height="100%" v-if="activeType === 'fund'" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column label="业务时间" min-width="165">
            <template #default="{ row }">{{ formatDateTime(row.occurredAt) }}</template>
          </el-table-column>
          <el-table-column prop="fundName" label="资金账户" min-width="140">
            <template #default="{ row }">{{ row.fundName || `账户 #${row.fundId}` }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }"><el-tag :type="actionType(row.action)">{{ actionText(row.action) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="变动金额" min-width="120">
            <template #default="{ row }">{{ row.amount == null ? '—' : formatMoney(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="余额变化" min-width="200">
            <template #default="{ row }">{{ formatMoney(row.balanceBefore) }} → {{ formatMoney(row.balanceAfter) }}</template>
          </el-table-column>
          <el-table-column prop="category" label="分类" min-width="100">
            <template #default="{ row }">{{ row.category || '—' }}</template>
          </el-table-column>
          <el-table-column label="负责人" min-width="120">
            <template #default="{ row }">{{ staffLabel(row.responsibleStaffId) }}</template>
          </el-table-column>
          <el-table-column prop="recipient" label="收款方" min-width="120">
            <template #default="{ row }">{{ row.recipient || '—' }}</template>
          </el-table-column>
          <el-table-column prop="location" label="地点" min-width="120">
            <template #default="{ row }">{{ row.location || '—' }}</template>
          </el-table-column>
          <el-table-column label="证明图片" min-width="100">
            <template #default="{ row }">
              <a v-if="proofImageUrl(row.proofImageUrl)" :href="proofImageUrl(row.proofImageUrl)" target="_blank" rel="noopener noreferrer">查看链接</a>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column prop="operatorUsername" label="操作人" min-width="110" />
          <el-table-column prop="remark" label="备注" min-width="160">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <template #empty><el-empty description="暂无符合条件的资金流水" /></template>
        </el-table>

        <el-table height="100%" v-else :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column label="操作时间" min-width="165">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column prop="assetName" label="资产" min-width="150">
            <template #default="{ row }">{{ row.assetName || `资产 #${row.assetId}` }}</template>
          </el-table-column>
          <el-table-column prop="category" label="分类" min-width="110">
            <template #default="{ row }">{{ row.category || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }"><el-tag :type="actionType(row.action)">{{ actionText(row.action) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="购入金额 / 价值变化" min-width="230">
            <template #default="{ row }">
              <div>{{ row.amount == null ? '—' : formatMoney(row.amount) }}</div>
              <small>{{ row.valueBefore == null ? '—' : formatMoney(row.valueBefore) }} → {{ formatMoney(row.valueAfter) }}</small>
            </template>
          </el-table-column>
          <el-table-column label="状态变化" min-width="140">
            <template #default="{ row }">{{ row.statusBefore || '—' }} → {{ row.statusAfter || '—' }}</template>
          </el-table-column>
          <el-table-column prop="operatorUsername" label="操作人" min-width="110" />
          <el-table-column prop="remark" label="备注" min-width="180">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <template #empty><el-empty description="暂无符合条件的资产流水" /></template>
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
        @current-change="loadLogs"
      />
    </el-card>
  </section>
</template>

<style scoped>
.property-logs-page { min-width: 0; }
.property-logs-card { min-width: 0; }
.property-log-tabs { margin-bottom: 14px; }
.log-filters { display: grid; grid-template-columns: repeat(4, minmax(150px, 1fr)); gap: 12px; margin-bottom: 18px; }
.log-filters :deep(.el-select), .log-filters :deep(.el-input), .log-filters :deep(.el-date-editor) { width: 100%; }
.filter-actions { display: flex; gap: 8px; }
.property-log-table-wrap { width: 100%; overflow-x: auto; }
.property-log-alert { margin-bottom: 16px; }
.property-logs-page small { color: #8a94a6; }
.property-pagination { justify-content: flex-end; margin-top: 18px; }

@media (max-width: 960px) {
  .log-filters { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 600px) {
  .log-filters { grid-template-columns: 1fr; }
  .property-logs-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
}
</style>
