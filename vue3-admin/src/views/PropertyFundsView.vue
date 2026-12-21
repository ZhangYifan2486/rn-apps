<script setup>
import { useAuthStore } from "../stores/auth"
const auth = useAuthStore()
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
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { useRouter } from 'vue-router'
import { propertyApi } from '../api'

const router = useRouter()
const funds = ref([])
const categoryOptions = ref([])
const staffOptions = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const uploadingIcon = ref(false)
const dialogOpen = ref(false)
const transactionDialogOpen = ref(false)
const editingId = ref(null)
const selectedFund = ref(null)
const errorMessage = ref('')
const formRef = ref()
const transactionFormRef = ref()
const keyword = ref('')
const statusFilter = ref('')
const transactionForm = reactive({
  action: 'INCREASE',
  amount: null,
  categoryId: null,
  responsibleStaffId: null,
  proofImageUrl: '',
  location: '',
  occurredAt: '',
  recipient: '',
  remark: '',
})
const form = reactive({
  name: '',
  accountName: '',
  accountNumber: '',
  icon: '💰',
  managerStaffId: null,
  ownerStaffId: null,
  remark: '',
})

const activeCount = computed(() => funds.value.filter((fund) => fund.status === 'ACTIVE').length)
const pageBalance = computed(() => funds.value
  .filter((fund) => fund.status === 'ACTIVE')
  .reduce((sum, fund) => sum + Number(fund.balance || 0), 0))
const formRules = {
  name: [{ required: true, whitespace: true, message: '请输入资金名称', trigger: 'blur' }],
}
const transactionRules = {
  amount: [{ required: true, message: '请输入操作金额', trigger: 'change' }],
}

function staffLabel(id) {
  if (id == null) return '—'
  const staff = staffOptions.value.find((item) => item.id === id)
  return staff ? `${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}` : '—'
}

function isUploadedIcon(icon) {
  return typeof icon === 'string' && icon.startsWith('/public/property-icons/')
}

function iconUrl(icon) {
  if (!isUploadedIcon(icon)) return ''
  const baseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin
  return `${new URL(baseUrl, window.location.origin).origin}${icon}`
}

function formatMoney(value) {
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(Number(value || 0))
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

function statusText(status) {
  return status === 'ACTIVE' ? '正常' : status === 'ARCHIVED' ? '已归档' : status || '—'
}

function maskedAccount(value) {
  if (!value) return '未填写'
  return `•••• ${String(value).slice(-4)}`
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const [result, staff] = await Promise.all([
      propertyApi.fundPage({
        current: page,
        size: pageSize,
        keyword: keyword.value.trim() || undefined,
        status: statusFilter.value || undefined,
      }),
      staffOptions.value.length ? Promise.resolve(staffOptions.value) : propertyApi.staffOptions(),
    ])
    funds.value = result?.records || []
    current.value = Number(result?.current || page)
    total.value = Number(result?.total || 0)
    staffOptions.value = staff || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    name: '',
    accountName: '',
    accountNumber: '',
    icon: '💰',
    managerStaffId: null,
    ownerStaffId: null,
    remark: '',
  })
}

function openCreate() {
  editingId.value = null
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(fund) {
  editingId.value = fund.id
  Object.assign(form, {
    name: fund.name || '',
    accountName: fund.accountName || '',
    accountNumber: fund.accountNumber || '',
    icon: fund.icon || '💰',
    managerStaffId: fund.managerStaffId ?? null,
    ownerStaffId: fund.ownerStaffId ?? null,
    remark: fund.remark || '',
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function uploadIcon(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 1_000_000) {
    errorMessage.value = '图标图片不能超过 1 MB'
    ElMessage.error(errorMessage.value)
    return
  }
  const data = new FormData()
  data.append('file', file)
  uploadingIcon.value = true
  errorMessage.value = ''
  try {
    form.icon = await propertyApi.uploadIcon(data)
    ElMessage.success('图标上传成功')
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    uploadingIcon.value = false
  }
}

async function saveFund() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      name: form.name.trim(),
      accountName: form.accountName.trim() || null,
      accountNumber: form.accountNumber.trim() || null,
      icon: form.icon.trim() || null,
      managerStaffId: form.managerStaffId || null,
      ownerStaffId: form.ownerStaffId || null,
      remark: form.remark.trim() || null,
    }
    if (editingId.value) {
      await propertyApi.updateFund(editingId.value, payload)
      ElMessage.success('资金账户已更新')
    } else {
      await propertyApi.createFund(payload)
      ElMessage.success('资金账户已创建')
    }
    dialogOpen.value = false
    await loadPage(editingId.value ? current.value : 1)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openTransaction(fund, action) {
  selectedFund.value = fund
  Object.assign(transactionForm, {
    action,
    amount: null,
    categoryId: null,
    responsibleStaffId: null,
    proofImageUrl: '',
    location: '',
    occurredAt: '',
    recipient: '',
    remark: '',
  })
  transactionDialogOpen.value = true
}

async function submitTransaction() {
  if (!transactionFormRef.value || !selectedFund.value) return
  try {
    await transactionFormRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  errorMessage.value = ''
  try {
    await propertyApi.transactFund(selectedFund.value.id, {
      action: transactionForm.action,
      amount: Number(transactionForm.amount),
      categoryId: transactionForm.categoryId || null,
      responsibleStaffId: transactionForm.responsibleStaffId || null,
      proofImageUrl: transactionForm.proofImageUrl.trim() || null,
      location: transactionForm.location.trim() || null,
      occurredAt: transactionForm.occurredAt || null,
      recipient: transactionForm.recipient.trim() || null,
      remark: transactionForm.remark.trim() || null,
    })
    ElMessage.success(transactionForm.action === 'INCREASE' ? '资金已增加' : '资金已扣减')
    transactionDialogOpen.value = false
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function loadCategoryOptions() {
  try {
    categoryOptions.value = (await propertyApi.categoryOptions()) || []
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function archiveFund(fund) {
  try {
    await ElMessageBox.confirm(
      `确定归档“${fund.name}”吗？余额和历史流水会保留，归档后不能继续调整余额。`,
      '归档资金账户',
      { confirmButtonText: '归档', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  errorMessage.value = ''
  try {
    await propertyApi.archiveFund(fund.id)
    ElMessage.success('资金账户已归档')
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  }
}

function goToLogs(fund) {
  router.push({ name: 'property-logs', query: { type: 'fund', fundId: String(fund.id) } })
}

onMounted(() => {
  loadPage(1)
  loadCategoryOptions()
})
</script>

<template>
  <section class="page-section property-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · FUNDS</span>
        <h1>资金管理</h1>
        <p>管理账户余额、职员归属及每笔资金增减流水。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增资金账户</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>账户总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页正常账户</span><strong>{{ activeCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>当前页余额合计</span><strong>{{ formatMoney(pageBalance) }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel property-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>资金账户</h2>
          <p>扣减余额与流水在同一事务内保存；删除操作采用归档以保留财务记录。</p>
        </div>
        <div class="inline-search">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索名称或账户"
            @keyup.enter="loadPage(1)"
          />
          <el-select v-model="statusFilter" clearable placeholder="全部状态" class="status-select">
            <el-option label="正常" value="ACTIVE" />
            <el-option label="已归档" value="ARCHIVED" />
          </el-select>
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
          <el-button plain :loading="loading" @click="loadPage()">刷新</el-button>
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
        <el-table height="100%" :data="funds" row-key="id" stripe v-loading="loading">
          <el-table-column label="资金账户" min-width="200">
            <template #default="{ row }">
              <div class="property-name">
                <span class="property-icon">
                  <img v-if="isUploadedIcon(row.icon)" :src="iconUrl(row.icon)" alt="" />
                  <span v-else>{{ row.icon || '💰' }}</span>
                </span>
                <span>{{ row.name }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="账户信息" min-width="190">
            <template #default="{ row }">
              <div class="account-cell">
                <span>{{ row.accountName || '未设置账户' }}</span>
                <small>{{ maskedAccount(row.accountNumber) }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="余额" min-width="150" align="right">
            <template #default="{ row }"><strong class="balance-value">{{ formatMoney(row.balance) }}</strong></template>
          </el-table-column>
          <el-table-column label="管理人 / 所属人" min-width="210">
            <template #default="{ row }">
              <div class="staff-cell">
                <span>{{ staffLabel(row.managerStaffId) }}</span>
                <small>{{ staffLabel(row.ownerStaffId) }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="更新时间" min-width="165">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" min-width="260" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goToLogs(row)">流水</el-button>
              <el-button v-if="row.status === 'ACTIVE'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status === 'ACTIVE'" link type="success" @click="openTransaction(row, 'INCREASE')">增加</el-button>
              <el-button v-if="row.status === 'ACTIVE'" link type="warning" @click="openTransaction(row, 'DECREASE')">扣减</el-button>
              <el-button v-if="row.status === 'ACTIVE'" link type="danger" @click="archiveFund(row)">归档</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无资金账户" />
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
      :title="editingId ? '编辑资金账户' : '新增资金账户'"
      width="720px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="property-form-grid">
          <el-form-item label="资金名称" prop="name">
            <el-input v-model="form.name" maxlength="128" />
          </el-form-item>
          <el-form-item label="账户名称">
            <el-input v-model="form.accountName" maxlength="128" placeholder="例如：工商银行基本户" />
          </el-form-item>
          <el-form-item label="账户号码">
            <el-input v-model="form.accountNumber" maxlength="128" autocomplete="off" />
          </el-form-item>
          <el-form-item label="图标">
            <div class="icon-editor">
              <el-input v-model="form.icon" maxlength="500" placeholder="选择 Emoji 或上传图片" />
              <label class="icon-upload">
                <el-button plain :loading="uploadingIcon">上传图片</el-button>
                <input type="file" accept="image/png,image/jpeg,image/gif" @change="uploadIcon" />
              </label>
            </div>
            <div class="emoji-options">
              <button
                v-for="emoji in ['💰', '🏦', '💳', '💵', '🪙', '📈']"
                :key="emoji"
                type="button"
                :class="{ selected: form.icon === emoji }"
                @click="form.icon = emoji"
              >{{ emoji }}</button>
            </div>
          </el-form-item>
          <el-form-item label="管理人">
            <el-select v-model="form.managerStaffId" clearable filterable placeholder="选择职员">
              <el-option
                v-for="staff in staffOptions"
                :key="staff.id"
                :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
                :value="staff.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item v-if="auth.userType === 'ADMIN'" label="所属人">
            <el-select v-model="form.ownerStaffId" clearable filterable placeholder="选择职员">
              <el-option
                v-for="staff in staffOptions"
                :key="staff.id"
                :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
                :value="staff.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="备注" class="property-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveFund">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="transactionDialogOpen"
      :title="transactionForm.action === 'INCREASE' ? '增加资金' : '扣减资金'"
      width="760px"
      destroy-on-close
    >
      <p class="transaction-intro">
        {{ selectedFund?.name }} · 当前余额 {{ formatMoney(selectedFund?.balance) }}
      </p>
      <el-form ref="transactionFormRef" :model="transactionForm" :rules="transactionRules" label-position="top">
        <div class="property-form-grid">
          <el-form-item label="金额" prop="amount">
            <el-input-number
              v-model="transactionForm.amount"
              :min="0.01"
              :precision="2"
              :step="100"
              controls-position="right"
            />
          </el-form-item>
          <el-form-item label="分类（可选）">
            <el-select v-model="transactionForm.categoryId" filterable clearable placeholder="选择分类">
              <el-option v-for="category in categoryOptions" :key="category.id" :label="category.name" :value="category.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="负责人（可选）">
            <el-select v-model="transactionForm.responsibleStaffId" clearable filterable placeholder="选择职员">
              <el-option
                v-for="staff in staffOptions"
                :key="staff.id"
                :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
                :value="staff.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="收款方（可选）">
            <el-select v-model="transactionForm.recipient" filterable allow-create default-first-option clearable placeholder="选择或输入收款方">
              <el-option v-for="recipient in ['供应商', '员工', '客户', '其他']" :key="recipient" :label="recipient" :value="recipient" />
            </el-select>
          </el-form-item>
          <el-form-item label="地点（可选）">
            <el-input v-model="transactionForm.location" maxlength="255" />
          </el-form-item>
          <el-form-item label="记账时间（可选）">
            <el-date-picker
              v-model="transactionForm.occurredAt"
              type="datetime"
              clearable
              value-format="YYYY-MM-DD[T]HH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              time-format="HH:mm"
              placeholder="默认使用提交时刻"
            />
          </el-form-item>
          <el-form-item label="证明图片链接（可选）" class="property-form-span">
            <el-input v-model="transactionForm.proofImageUrl" type="url" maxlength="2000" placeholder="https://... 或 /public/..." />
          </el-form-item>
          <el-form-item label="备注（可选）" class="property-form-span">
            <el-input v-model="transactionForm.remark" type="textarea" :rows="2" maxlength="500" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="transactionDialogOpen = false">取消</el-button>
        <el-button
          :type="transactionForm.action === 'INCREASE' ? 'success' : 'warning'"
          :loading="saving"
          @click="submitTransaction"
        >确认{{ transactionForm.action === 'INCREASE' ? '增加' : '扣减' }}</el-button>
      </template>
    </el-dialog>

  </section>
</template>

<style scoped>
.property-page { min-width: 0; }
.property-table-card { min-width: 0; }
.property-table-wrap { width: 100%; overflow-x: auto; }
.property-name { display: flex; align-items: center; gap: 10px; min-height: 34px; }
.property-icon { display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; flex: 0 0 32px; border-radius: 9px; background: #f0f4f8; font-size: 19px; overflow: hidden; }
.property-icon img { width: 100%; height: 100%; object-fit: cover; }
.account-cell, .staff-cell { display: grid; gap: 3px; }
.account-cell small, .staff-cell small { color: #8a94a6; }
.balance-value { color: #1d7a59; font-variant-numeric: tabular-nums; }
.property-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 20px; }
.property-form-grid :deep(.el-select), .property-form-grid :deep(.el-input-number),
.property-form-grid :deep(.el-date-editor.el-input) { width: 100%; }
.property-form-span { grid-column: 1 / -1; }
.icon-editor { display: flex; align-items: center; gap: 8px; width: 100%; }
.icon-editor :deep(.el-input) { flex: 1; }
.icon-upload { position: relative; }
.icon-upload input { position: absolute; inset: 0; width: 100%; opacity: 0; cursor: pointer; }
.emoji-options { display: flex; gap: 6px; margin-top: 8px; }
.emoji-options button { width: 32px; height: 30px; border: 1px solid #dfe5ec; border-radius: 7px; background: white; cursor: pointer; font-size: 17px; }
.emoji-options button.selected { border-color: #409eff; background: #ecf5ff; }
.property-alert { margin-bottom: 16px; }
.property-pagination { justify-content: flex-end; margin-top: 18px; }
.transaction-intro { margin: 0 0 20px; color: #606266; }
.status-select { width: 130px; }

@media (max-width: 760px) {
  .property-form-grid { grid-template-columns: 1fr; }
  .property-form-span { grid-column: auto; }
  .property-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
  .property-page :deep(.inline-search) { flex-wrap: wrap; }
  .property-page :deep(.el-dialog) { width: 94vw !important; }
}
</style>
