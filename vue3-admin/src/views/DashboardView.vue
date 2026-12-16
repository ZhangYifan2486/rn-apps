<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElAlert, ElCard, ElEmpty, ElTable, ElTableColumn, ElTag } from 'element-plus'
import {
  datacenterApi,
  loginLogApi,
  nfcDeviceApi,
  projectTaskApi,
  propertyApi,
  staffApi,
  visitFormApi,
  visitorApi,
} from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const errorMessage = ref('')
const propertyDenied = ref(false)
const fundsAvailable = ref(false)
const assetsAvailable = ref(false)

const stats = reactive({
  staff: null,
  applications: null,
  pendingForms: null,
  approvedForms: null,
  rejectedForms: null,
  visitors: null,
  serversUp: null,
  serversTotal: null,
  fundsActive: null,
  fundBalance: null,
  assetTotal: null,
  assetValue: null,
  projectTotal: null,
  projectActive: null,
  nfcTotal: null,
  nfcIssued: null,
})

const recentForms = ref([])
const servers = ref([])
const sitesCount = ref(null)
const funds = ref([])
const assetStats = reactive({ active: 0, consumed: 0, archived: 0, other: 0 })
const recentLogs = ref([])
const projects = ref([])
const loginLogs = ref([])
const nfcStats = reactive({
  unissued: null,
  issued_to_staff: null,
  issued_to_visitor: null,
  recycled: null,
  disabled: null,
})

const currentMenus = computed(() => {
  const result = []
  function visit(nodes, depth = 0) {
    for (const node of nodes) {
      result.push({ ...node, depth })
      visit(node.children || [], depth + 1)
    }
  }
  visit(auth.menus)
  return result
})

const topFunds = computed(() => [...funds.value]
  .sort((a, b) => Number(b.balance || 0) - Number(a.balance || 0))
  .slice(0, 5))

const recentProjects = computed(() => projects.value.slice(0, 5))

const nfcRows = computed(() => [
  { key: 'issued_to_staff', label: '员工持有', value: nfcStats.issued_to_staff, type: 'success' },
  { key: 'issued_to_visitor', label: '访客持有', value: nfcStats.issued_to_visitor, type: 'warning' },
  { key: 'unissued', label: '未发放', value: nfcStats.unissued, type: 'info' },
  { key: 'recycled', label: '已回收', value: nfcStats.recycled, type: 'info' },
  { key: 'disabled', label: '已禁用', value: nfcStats.disabled, type: 'danger' },
])

const nfcMax = computed(() => Math.max(
  1,
  ...nfcRows.value.map((row) => Number(row.value || 0)),
))

const fundBalanceText = computed(() => formatMoney(stats.fundBalance))

function formatMoney(value) {
  if (value == null) return '—'
  return `¥${new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Number(value || 0))}`
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function maskAccount(value) {
  if (!value) return '未填写账号'
  return `•••• ${String(value).slice(-4)}`
}

function flattenTree(nodes, result = []) {
  for (const node of nodes || []) {
    result.push(node)
    flattenTree(node.children || [], result)
  }
  return result
}

function formStatusType(status) {
  if (status === '已通过') return 'success'
  if (status === '已拒绝') return 'danger'
  return 'warning'
}

function serverStatusText(status) {
  if (status === 'UP') return '在线'
  if (status === 'DOWN') return '离线'
  return '未知'
}

function serverStatusType(status) {
  if (status === 'UP') return 'success'
  if (status === 'DOWN') return 'danger'
  return 'info'
}

const projectStatusText = { ACTIVE: '进行中', ARCHIVED: '已归档', DISCARDED: '已废弃' }
function projectStatusType(status) {
  if (status === 'ACTIVE') return 'success'
  if (status === 'DISCARDED') return 'danger'
  return 'info'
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
  if (action === 'INCREASE' || action === 'PURCHASE') return 'success'
  if (action === 'DECREASE' || action === 'CONSUME') return 'warning'
  if (action === 'ARCHIVE') return 'info'
  return ''
}

function formatLogAmount(log) {
  if (log.amount == null) return '—'
  const abs = formatMoney(Math.abs(Number(log.amount)))
  if (log.action === 'INCREASE' || log.action === 'PURCHASE') return `+${abs}`
  if (log.action === 'DECREASE' || log.action === 'CONSUME') return `-${abs}`
  return abs
}

function logAmountClass(log) {
  if (log.action === 'INCREASE' || log.action === 'PURCHASE') return 'log-amount-in'
  if (log.action === 'DECREASE' || log.action === 'CONSUME') return 'log-amount-out'
  return ''
}

onMounted(async () => {
  const requests = {
    staff: staffApi.page({ current: 1, size: 1 }),
    forms: visitFormApi.page({ current: 1, size: 5 }),
    pending: visitFormApi.page({ current: 1, size: 1, status: '待审批' }),
    approved: visitFormApi.page({ current: 1, size: 1, status: '已通过' }),
    rejected: visitFormApi.page({ current: 1, size: 1, status: '已拒绝' }),
    visitors: visitorApi.page({ current: 1, size: 1 }),
    servers: datacenterApi.servers(),
    sites: datacenterApi.sites(),
    funds: propertyApi.fundPage({ current: 1, size: 200, status: 'ACTIVE' }),
    fundLogs: propertyApi.fundLogPage({ current: 1, size: 6 }),
    assetLogs: propertyApi.assetLogPage({ current: 1, size: 6 }),
    assets: propertyApi.assets(),
    projects: projectTaskApi.projects(),
    loginLogs: loginLogApi.page({ current: 1, size: 5 }),
    nfcTotal: nfcDeviceApi.page({ current: 1, size: 1 }),
    nfcUnissued: nfcDeviceApi.page({ current: 1, size: 1, status: 'unissued' }),
    nfcIssuedStaff: nfcDeviceApi.page({ current: 1, size: 1, status: 'issued_to_staff' }),
    nfcIssuedVisitor: nfcDeviceApi.page({ current: 1, size: 1, status: 'issued_to_visitor' }),
    nfcRecycled: nfcDeviceApi.page({ current: 1, size: 1, status: 'recycled' }),
    nfcDisabled: nfcDeviceApi.page({ current: 1, size: 1, status: 'disabled' }),
  }

  const entries = Object.entries(requests)
  const results = await Promise.allSettled(entries.map(([, request]) => request))
  const settled = {}
  entries.forEach(([key], index) => {
    settled[key] = results[index]
  })

  const totalOf = (res) => (res?.status === 'fulfilled'
    ? Number(res.value?.total ?? 0)
    : null)

  if (settled.staff.status === 'fulfilled') stats.staff = Number(settled.staff.value?.total ?? 0)

  if (settled.forms.status === 'fulfilled') {
    recentForms.value = settled.forms.value?.records || []
    stats.applications = Number(settled.forms.value?.total ?? 0)
  }
  stats.pendingForms = totalOf(settled.pending)
  stats.approvedForms = totalOf(settled.approved)
  stats.rejectedForms = totalOf(settled.rejected)
  stats.visitors = totalOf(settled.visitors)

  if (settled.servers.status === 'fulfilled') {
    servers.value = settled.servers.value || []
    stats.serversTotal = servers.value.length
    stats.serversUp = servers.value.filter((server) => server.pingStatus === 'UP').length
  }
  if (settled.sites.status === 'fulfilled') sitesCount.value = (settled.sites.value || []).length

  const propertyResults = [settled.funds, settled.fundLogs, settled.assetLogs, settled.assets]
  if (propertyResults.every((res) => res.status === 'rejected')) {
    propertyDenied.value = true
  }

  if (settled.funds.status === 'fulfilled') {
    fundsAvailable.value = true
    const page = settled.funds.value || {}
    funds.value = page.records || []
    stats.fundsActive = Number(page.total ?? 0)
    stats.fundBalance = funds.value.reduce((sum, fund) => sum + Number(fund.balance || 0), 0)
  }

  if (settled.assets.status === 'fulfilled') {
    assetsAvailable.value = true
    const nodes = flattenTree(settled.assets.value || [])
    let activeValue = 0
    for (const node of nodes) {
      const status = node.status || 'OTHER'
      if (status === 'ACTIVE') {
        assetStats.active += 1
        if ((node.children?.length || 0) === 0) {
          activeValue += Number(node.estimatedValue || 0)
        }
      } else if (status === 'CONSUMED') {
        assetStats.consumed += 1
      } else if (status === 'ARCHIVED') {
        assetStats.archived += 1
      } else {
        assetStats.other += 1
      }
    }
    stats.assetTotal = nodes.length
    stats.assetValue = activeValue
  }

  const fundLogs = settled.fundLogs.status === 'fulfilled'
    ? (settled.fundLogs.value?.records || [])
    : []
  const assetLogs = settled.assetLogs.status === 'fulfilled'
    ? (settled.assetLogs.value?.records || [])
    : []
  recentLogs.value = [
    ...fundLogs.map((log) => ({
      key: `fund-${log.id}`,
      type: '资金',
      target: log.fundName || `资金账户 #${log.fundId ?? '—'}`,
      action: log.action,
      amount: log.amount,
      operator: log.operatorUsername,
      time: log.createdAt || log.occurredAt,
    })),
    ...assetLogs.map((log) => ({
      key: `asset-${log.id}`,
      type: '资产',
      target: log.assetName || `资产 #${log.assetId ?? '—'}`,
      action: log.action,
      amount: log.amount,
      operator: log.operatorUsername,
      time: log.createdAt,
    })),
  ]
    .sort((a, b) => String(b.time || '').localeCompare(String(a.time || '')))
    .slice(0, 6)

  if (settled.projects.status === 'fulfilled') {
    projects.value = settled.projects.value || []
    stats.projectTotal = projects.value.length
    stats.projectActive = projects.value.filter((project) => project.status === 'ACTIVE').length
  }

  if (settled.loginLogs.status === 'fulfilled') {
    loginLogs.value = settled.loginLogs.value?.records || []
  }

  stats.nfcTotal = totalOf(settled.nfcTotal)
  nfcStats.unissued = totalOf(settled.nfcUnissued)
  nfcStats.issued_to_staff = totalOf(settled.nfcIssuedStaff)
  nfcStats.issued_to_visitor = totalOf(settled.nfcIssuedVisitor)
  nfcStats.recycled = totalOf(settled.nfcRecycled)
  nfcStats.disabled = totalOf(settled.nfcDisabled)
  if (nfcStats.issued_to_staff != null && nfcStats.issued_to_visitor != null) {
    stats.nfcIssued = nfcStats.issued_to_staff + nfcStats.issued_to_visitor
  }

  const failed = results.find((result) => result.status === 'rejected')
  if (failed) {
    errorMessage.value = propertyDenied.value
      ? '财产数据仅系统管理员可查看，其余模块数据不受影响'
      : (failed.reason?.message || '部分统计信息暂时不可用')
  }
})
</script>

<template>
  <section class="page-section">
    <div class="welcome-banner">
      <div>
        <span class="eyebrow eyebrow-light">OVERVIEW</span>
        <h1>你好，{{ auth.displayName || auth.username }}</h1>
        <p>实时掌握访客审批、服务器运行、财产管理与项目进展。</p>
      </div>
      <div class="welcome-decoration">Y</div>
    </div>

    <el-alert
      v-if="errorMessage"
      :title="errorMessage"
      type="warning"
      show-icon
      :closable="false"
      class="dashboard-alert"
    />

    <div class="overview-grid dashboard-overview">
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-violet">审</span>
          <div><span>待审批访客单</span><strong>{{ stats.pendingForms ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'visit-forms' }" class="overview-link">去审批 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-blue">访</span>
          <div><span>访客档案</span><strong>{{ stats.visitors ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'visitors' }" class="overview-link">访客管理 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-green">服</span>
          <div>
            <span>服务器在线</span>
            <strong>{{ stats.serversUp ?? '—' }}<small class="stat-suffix"> / {{ stats.serversTotal ?? '—' }}</small></strong>
          </div>
          <RouterLink :to="{ name: 'datacenter-servers' }" class="overview-link">服务器管理 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-green">资</span>
          <div><span>资金余额合计</span><strong class="stat-money">{{ fundBalanceText }}</strong></div>
          <RouterLink :to="{ name: 'property-funds' }" class="overview-link">资金管理 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-blue">产</span>
          <div><span>资产登记数（在用 {{ assetsAvailable ? assetStats.active : '—' }}）</span><strong>{{ stats.assetTotal ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'property-assets' }" class="overview-link">资产管理 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-violet">项</span>
          <div><span>项目总数（进行中 {{ stats.projectActive ?? '—' }}）</span><strong>{{ stats.projectTotal ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'projects' }" class="overview-link">项目管理 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-violet">N</span>
          <div><span>NFC 在用设备</span><strong>{{ stats.nfcIssued ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'nfc-devices' }" class="overview-link">NFC 设备 <span>→</span></RouterLink>
        </article>
      </el-card>
      <el-card shadow="never" class="dashboard-stat-card">
        <article class="overview-card">
          <span class="overview-icon icon-blue">职</span>
          <div><span>在册职员</span><strong>{{ stats.staff ?? '—' }}</strong></div>
          <RouterLink :to="{ name: 'staff' }" class="overview-link">职员管理 <span>→</span></RouterLink>
        </article>
      </el-card>
    </div>

    <div class="dashboard-panels">
      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>访客申请单</h2>
            <p>共 {{ stats.applications ?? '—' }} 条申请记录，最新 5 条如下。</p>
          </div>
          <RouterLink :to="{ name: 'visit-forms' }" class="panel-link">全部申请 →</RouterLink>
        </div>
        <div class="pill-row">
          <el-tag type="warning" effect="light">待审批 {{ stats.pendingForms ?? '—' }}</el-tag>
          <el-tag type="success" effect="light">已通过 {{ stats.approvedForms ?? '—' }}</el-tag>
          <el-tag type="danger" effect="light">已拒绝 {{ stats.rejectedForms ?? '—' }}</el-tag>
        </div>
        <div v-if="recentForms.length" class="table-wrap">
          <el-table :data="recentForms" size="small" class="dashboard-table">
            <el-table-column prop="id" label="单号" width="70" />
            <el-table-column label="来访事由" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.doWhat || '—' }}</template>
            </el-table-column>
            <el-table-column label="被访职员" width="92">
              <template #default="{ row }">{{ row.visitEmployer || '—' }}</template>
            </el-table-column>
            <el-table-column label="来访时间" min-width="130">
              <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="88">
              <template #default="{ row }">
                <el-tag size="small" :type="formStatusType(row.status)">{{ row.status || '未知' }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <el-empty v-else description="暂无访客申请单" :image-size="64" />
      </section>

      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>服务器状态</h2>
            <p>
              {{ sitesCount ?? '—' }} 个站点 · 在线 {{ stats.serversUp ?? '—' }} / {{ stats.serversTotal ?? '—' }} 台
            </p>
          </div>
          <RouterLink :to="{ name: 'datacenter-servers' }" class="panel-link">服务器管理 →</RouterLink>
        </div>
        <div v-if="servers.length" class="table-wrap">
          <el-table :data="servers.slice(0, 6)" size="small" class="dashboard-table">
            <el-table-column label="服务器" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">
                <strong class="cell-strong">{{ row.name || '未命名' }}</strong>
                <small class="cell-sub">{{ row.ipAddress || '—' }}</small>
              </template>
            </el-table-column>
            <el-table-column label="所属站点" min-width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.siteName || '—' }}</template>
            </el-table-column>
            <el-table-column label="服务" width="64">
              <template #default="{ row }">{{ row.services?.length || 0 }}</template>
            </el-table-column>
            <el-table-column label="延迟" width="78">
              <template #default="{ row }">{{ row.pingLatencyMs != null ? `${row.pingLatencyMs} ms` : '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="78">
              <template #default="{ row }">
                <el-tag size="small" :type="serverStatusType(row.pingStatus)">{{ serverStatusText(row.pingStatus) }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <el-empty v-else description="暂无服务器配置" :image-size="64" />
        <p v-if="servers.length > 6" class="panel-footnote">仅展示前 6 台服务器，共 {{ servers.length }} 台。</p>
      </section>

      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>资金账户</h2>
            <p>
              活跃账户 {{ fundsAvailable ? (stats.fundsActive ?? '—') : '—' }} 个 · 余额合计 {{ fundBalanceText }}
            </p>
          </div>
          <RouterLink :to="{ name: 'property-funds' }" class="panel-link">资金管理 →</RouterLink>
        </div>
        <p v-if="propertyDenied" class="panel-hint">财产数据仅系统管理员可查看。</p>
        <div v-else-if="topFunds.length" class="fund-list">
          <div v-for="fund in topFunds" :key="fund.id" class="fund-row">
            <div class="fund-main">
              <strong>{{ fund.name || '未命名账户' }}</strong>
              <small>{{ fund.accountName || '未填写户名' }} · {{ maskAccount(fund.accountNumber) }}</small>
            </div>
            <em>{{ formatMoney(fund.balance) }}</em>
          </div>
          <p v-if="(stats.fundsActive || 0) > topFunds.length" class="panel-footnote">
            仅展示余额最高的 {{ topFunds.length }} 个账户，共 {{ stats.fundsActive }} 个活跃账户。
          </p>
        </div>
        <el-empty v-else description="暂无资金账户" :image-size="64" />
      </section>

      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>资产概览</h2>
            <p>
              共 {{ stats.assetTotal ?? '—' }} 项资产 · 在用估值 {{ formatMoney(stats.assetValue) }}
            </p>
          </div>
          <RouterLink :to="{ name: 'property-assets' }" class="panel-link">资产管理 →</RouterLink>
        </div>
        <p v-if="propertyDenied" class="panel-hint">财产数据仅系统管理员可查看。</p>
        <template v-else>
          <div class="asset-stat-grid">
            <div class="asset-stat asset-stat-active">
              <span>在用</span>
              <strong>{{ assetsAvailable ? assetStats.active : '—' }}</strong>
            </div>
            <div class="asset-stat asset-stat-consumed">
              <span>已消耗</span>
              <strong>{{ assetsAvailable ? assetStats.consumed : '—' }}</strong>
            </div>
            <div class="asset-stat asset-stat-archived">
              <span>已归档</span>
              <strong>{{ assetsAvailable ? assetStats.archived : '—' }}</strong>
            </div>
          </div>
          <p class="panel-footnote">
            资产估值按“在用”状态的预估价值（estimatedValue）汇总。
          </p>
        </template>
      </section>

      <section class="panel dashboard-panel panel-wide">
        <div class="panel-title-row">
          <div>
            <h2>最近财产动态</h2>
            <p>资金流水与资产操作的最近记录。</p>
          </div>
          <RouterLink :to="{ name: 'property-logs' }" class="panel-link">全部日志 →</RouterLink>
        </div>
        <p v-if="propertyDenied" class="panel-hint">财产数据仅系统管理员可查看。</p>
        <div v-else-if="recentLogs.length" class="table-wrap">
          <el-table :data="recentLogs" size="small" class="dashboard-table">
            <el-table-column label="类型" width="70">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="row.type === '资金' ? 'primary' : 'info'">{{ row.type }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="对象" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.target }}</template>
            </el-table-column>
            <el-table-column label="操作" width="84">
              <template #default="{ row }">
                <el-tag size="small" :type="actionType(row.action)">{{ actionText(row.action) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="130">
              <template #default="{ row }">
                <span :class="logAmountClass(row)">{{ formatLogAmount(row) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作人" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.operator || '—' }}</template>
            </el-table-column>
            <el-table-column label="时间" min-width="140">
              <template #default="{ row }">{{ formatDateTime(row.time) }}</template>
            </el-table-column>
          </el-table>
        </div>
        <el-empty v-else description="暂无财产操作记录" :image-size="64" />
      </section>
    </div>

    <div class="dashboard-panels-3">
      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>项目概览</h2>
            <p>共 {{ stats.projectTotal ?? '—' }} 个项目 · 进行中 {{ stats.projectActive ?? '—' }} 个</p>
          </div>
          <RouterLink :to="{ name: 'projects' }" class="panel-link">项目管理 →</RouterLink>
        </div>
        <div v-if="recentProjects.length" class="simple-list">
          <div v-for="project in recentProjects" :key="project.id" class="simple-row">
            <div class="simple-main">
              <strong>{{ project.name || '未命名项目' }}</strong>
              <small>{{ formatDateTime(project.updatedAt) }}</small>
            </div>
            <el-tag size="small" :type="projectStatusType(project.status)">
              {{ projectStatusText[project.status] || project.status || '—' }}
            </el-tag>
          </div>
        </div>
        <el-empty v-else description="暂无项目" :image-size="64" />
      </section>

      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>NFC 设备</h2>
            <p>共 {{ stats.nfcTotal ?? '—' }} 台设备 · 在用 {{ stats.nfcIssued ?? '—' }} 台</p>
          </div>
          <RouterLink :to="{ name: 'nfc-devices' }" class="panel-link">NFC 管理 →</RouterLink>
        </div>
        <div class="nfc-list">
          <div v-for="row in nfcRows" :key="row.key" class="nfc-row">
            <span class="nfc-label">
              <el-tag size="small" :type="row.type" effect="light">{{ row.label }}</el-tag>
            </span>
            <div class="nfc-bar">
              <span :style="{ width: `${Math.round(Number(row.value || 0) / nfcMax * 100)}%` }"></span>
            </div>
            <strong>{{ row.value ?? '—' }}</strong>
          </div>
        </div>
      </section>

      <section class="panel dashboard-panel">
        <div class="panel-title-row">
          <div>
            <h2>最近登录</h2>
            <p>最新 5 条后台登录记录。</p>
          </div>
          <RouterLink :to="{ name: 'login-logs' }" class="panel-link">登录日志 →</RouterLink>
        </div>
        <div v-if="loginLogs.length" class="simple-list">
          <div v-for="log in loginLogs" :key="log.id" class="simple-row">
            <div class="simple-main">
              <strong>{{ log.username || '—' }}</strong>
              <small>{{ formatDateTime(log.loginTime) }}</small>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无登录记录" :image-size="64" />
      </section>
    </div>

    <div class="dashboard-grid">
      <section class="panel quick-panel">
        <div class="panel-title-row">
          <div><h2>常用入口</h2><p>快速进入高频管理模块。</p></div>
          <span class="panel-label">QUICK</span>
        </div>
        <div class="quick-actions">
          <RouterLink :to="{ name: 'visit-forms' }" class="quick-action">
            <span class="quick-action-number">01</span><span><strong>申请单管理</strong><small>查看并审批访客来访申请</small></span><b>→</b>
          </RouterLink>
          <RouterLink :to="{ name: 'datacenter-servers' }" class="quick-action">
            <span class="quick-action-number">02</span><span><strong>服务器管理</strong><small>维护机房服务器与端口服务</small></span><b>→</b>
          </RouterLink>
          <RouterLink :to="{ name: 'property-funds' }" class="quick-action">
            <span class="quick-action-number">03</span><span><strong>资金管理</strong><small>登记资金账户与收支流水</small></span><b>→</b>
          </RouterLink>
          <RouterLink :to="{ name: 'property-assets' }" class="quick-action">
            <span class="quick-action-number">04</span><span><strong>资产管理</strong><small>维护资产台账与状态变更</small></span><b>→</b>
          </RouterLink>
          <RouterLink :to="{ name: 'nfc-devices' }" class="quick-action">
            <span class="quick-action-number">05</span><span><strong>NFC 设备</strong><small>发放、回收与禁用门禁设备</small></span><b>→</b>
          </RouterLink>
        </div>
      </section>

      <section class="panel current-menu-panel">
        <div class="panel-title-row">
          <div><h2>当前角色可见菜单</h2><p>登录接口返回的角色导航树</p></div>
          <el-tag type="info" effect="plain">{{ currentMenus.length }} 项</el-tag>
        </div>
        <div v-if="currentMenus.length" class="menu-preview-list">
          <div v-for="menu in currentMenus" :key="menu.id" class="menu-preview-row" :style="{ paddingLeft: `${menu.depth * 18}px` }">
            <span class="preview-dot"></span>
            <strong>{{ menu.name }}</strong>
            <code>{{ menu.path }}</code>
          </div>
        </div>
        <el-empty v-else description="暂无已授权菜单">
          <RouterLink :to="{ name: 'roles' }" class="overview-link">前往角色管理配置 →</RouterLink>
        </el-empty>
      </section>
    </div>
  </section>
</template>

<style scoped>
.dashboard-overview {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.stat-suffix {
  color: #475467;
  font-size: 13px;
  font-weight: 600;
}

.stat-money {
  font-size: 19px !important;
}

.dashboard-panels {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 15px;
}

.dashboard-panels-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 15px;
}

.dashboard-panel {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
  background: #fff;
}

.panel-wide {
  grid-column: 1 / -1;
}

.panel-link {
  flex-shrink: 0;
  padding: 4px 0;
  color: #3f5bd0;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.panel-link:hover {
  color: var(--blue-dark);
}

.panel-hint {
  padding: 18px;
  border: 1px dashed #e3e8f1;
  border-radius: 10px;
  color: #475467;
  font-size: 12px;
  text-align: center;
}

.panel-footnote {
  margin-top: 2px;
  color: #5b6779;
  font-size: 11px;
  line-height: 1.5;
}

.pill-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.table-wrap {
  width: 100%;
  overflow-x: auto;
}

.dashboard-table {
  width: 100%;
  --el-table-header-bg-color: #f8f9fc;
}

.cell-strong {
  display: block;
  color: #26344f;
  font-size: 12px;
  font-weight: 600;
}

.cell-sub {
  display: block;
  margin-top: 3px;
  color: #5b6779;
  font-size: 11px;
  line-height: 1.45;
}

.fund-list {
  display: grid;
  gap: 2px;
}

.fund-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-bottom: 1px solid #f1f3f8;
  padding: 11px 2px;
}

.fund-row:last-of-type {
  border-bottom: none;
}

.fund-main {
  min-width: 0;
}

.fund-main strong,
.fund-main small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fund-main strong {
  color: #26344f;
  font-size: 13px;
}

.fund-main small {
  margin-top: 4px;
  color: #5b6779;
  font-size: 11px;
  line-height: 1.45;
}

.fund-row em {
  flex-shrink: 0;
  color: #1d7a59;
  font-family: 'Manrope', sans-serif;
  font-size: 13px;
  font-style: normal;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.asset-stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.asset-stat {
  border-radius: 11px;
  padding: 14px;
  background: #f7f9fd;
}

.asset-stat span {
  display: block;
  color: #475467;
  font-size: 12px;
}

.asset-stat strong {
  display: block;
  margin-top: 6px;
  font-family: 'Manrope', sans-serif;
  font-size: 21px;
  font-weight: 750;
}

.asset-stat-active strong {
  color: #1d7a59;
}

.asset-stat-consumed strong {
  color: #b7791f;
}

.asset-stat-archived strong {
  color: #64748b;
}

.log-amount-in {
  color: #1d7a59;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.log-amount-out {
  color: #c24141;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.simple-list {
  display: grid;
}

.simple-row {
  display: flex;
  min-height: 50px;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  border-bottom: 1px solid #f1f3f8;
  padding: 8px 0;
}

.simple-row:last-child {
  border-bottom: none;
}

.simple-main {
  min-width: 0;
}

.simple-main strong,
.simple-main small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.simple-main strong {
  color: #344054;
  font-size: 13px;
}

.simple-main small {
  margin-top: 4px;
  color: #5b6779;
  font-size: 11px;
  line-height: 1.45;
}

.nfc-list {
  display: grid;
  gap: 12px;
}

.nfc-row {
  display: grid;
  grid-template-columns: minmax(72px, auto) 1fr 36px;
  align-items: center;
  gap: 10px;
}

.nfc-bar {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: #eef1f7;
}

.nfc-bar span {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #7b92f9, #4f6ef7);
}

.nfc-row strong {
  color: #26344f;
  font-family: 'Manrope', sans-serif;
  font-size: 12px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 1200px) {
  .dashboard-overview {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .dashboard-panels,
  .dashboard-panels-3 {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 680px) {
  .dashboard-overview {
    grid-template-columns: 1fr;
  }
}
</style>
