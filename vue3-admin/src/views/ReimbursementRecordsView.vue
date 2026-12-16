<script setup>
import { onMounted, reactive, ref } from 'vue'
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
import { employeeApi } from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()

const CATEGORIES = ['差旅', '办公', '招待', '交通', '其他']

const STATUS_OPTIONS = [
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
]

const statusLabel = { PENDING: '待审批', APPROVED: '已通过', REJECTED: '已驳回' }
const statusTagType = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')

const searchStaffId = ref(null)
const searchStatus = ref('')
const searchStartDate = ref('')
const searchEndDate = ref('')

const editOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive({
  staffId: null,
  category: '差旅',
  amount: 0,
  occurredDate: null,
  reason: '',
})

const formRules = {
  amount: [{ required: true, message: '请输入报销金额', trigger: 'blur' }],
  occurredDate: [{ required: true, message: '请选择费用发生日期', trigger: 'change' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.reimbursementPage({
      current: page,
      size: pageSize,
      staffId: searchStaffId.value ?? undefined,
      status: searchStatus.value || undefined,
      startDate: searchStartDate.value || undefined,
      endDate: searchEndDate.value || undefined,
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
  searchStaffId.value = null
  searchStatus.value = ''
  searchStartDate.value = ''
  searchEndDate.value = ''
  loadPage(1)
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function formatAmount(value) {
  return value == null ? '—' : Number(value).toFixed(2)
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    staffId: null,
    category: '差旅',
    amount: 0,
    occurredDate: null,
    reason: '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    staffId: row.staffId ?? null,
    category: row.category || '差旅',
    amount: row.amount ?? 0,
    occurredDate: row.occurredDate || null,
    reason: row.reason || '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

async function saveRecord() {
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
      staffId: form.staffId ?? null,
      category: form.category || null,
      amount: form.amount ?? null,
      occurredDate: form.occurredDate || null,
      reason: form.reason.trim() || null,
    }
    if (editingId.value) {
      await employeeApi.updateReimbursement(editingId.value, payload)
      ElMessage.success('报销记录已更新')
    } else {
      await employeeApi.createReimbursement(payload)
      ElMessage.success('报销已提交，等待审批')
    }
    editOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function auditRecord(row, status) {
  const actionText = status === 'APPROVED' ? '通过' : '驳回'
  try {
    await ElMessageBox.confirm(
      `确定${actionText}职员 ${row.staffName || row.staffId} 的 ${formatAmount(row.amount)} 元报销申请吗？`,
      `${actionText}报销`,
      { confirmButtonText: actionText, cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.auditReimbursement(row.id, status)
    ElMessage.success(`报销已${actionText}`)
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function deleteRecord(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除职员 ${row.staffName || row.staffId} 的报销记录吗？`,
      '删除报销记录',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.deleteReimbursement(row.id)
    ElMessage.success('报销记录已删除')
    if (records.value.length === 1 && current.value > 1) {
      current.value -= 1
    }
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">REIMBURSEMENT</span>
        <h1>报销管理</h1>
        <p>职员仅见自己的报销记录；leader 可见并审批本部门报销单；管理员可查看全部。</p>
      </div>
      <el-button type="primary" @click="openCreate">提交报销</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>记录总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>审批权限</span><strong>管理员 / leader</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>报销单据</h2>
          <p>按提交时间倒序；支持按职员 ID、审批状态与费用发生日期筛选。</p>
        </div>
        <div class="inline-search">
          <el-input-number v-model="searchStaffId" :min="1" controls-position="right" placeholder="职员 ID" />
          <el-select v-model="searchStatus" clearable placeholder="审批状态">
            <el-option v-for="option in STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-date-picker v-model="searchStartDate" type="date" value-format="YYYY-MM-DD" placeholder="费用日期起" />
          <el-date-picker v-model="searchEndDate" type="date" value-format="YYYY-MM-DD" placeholder="费用日期止" />
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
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
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column label="职员" min-width="130">
            <template #default="{ row }">
              <span>{{ row.staffName || '—' }}</span>
              <small class="employee-staff-id"> #{{ row.staffId }}</small>
            </template>
          </el-table-column>
          <el-table-column prop="category" label="分类" width="90">
            <template #default="{ row }">{{ row.category || '—' }}</template>
          </el-table-column>
          <el-table-column label="金额（元）" width="110">
            <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="费用日期" width="110">
            <template #default="{ row }">{{ formatDate(row.occurredDate) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="150">
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTagType[row.status] || 'info'">
                {{ statusLabel[row.status] || row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="210" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <template v-if="auth.canAudit && row.status === 'PENDING'">
                <el-button link type="success" @click="auditRecord(row, 'APPROVED')">通过</el-button>
                <el-button link type="warning" @click="auditRecord(row, 'REJECTED')">驳回</el-button>
              </template>
              <el-button link type="danger" @click="deleteRecord(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无报销记录" />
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

    <el-dialog v-model="editOpen" :title="editingId ? '编辑报销' : '提交报销'" width="640px" destroy-on-close>
      <el-alert
        title="职员提交时归属自动为本人；管理员代录需填写职员 ID。新报销单进入待审批状态。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="职员 ID（职员端留空）">
            <el-input-number v-model="form.staffId" :min="1" controls-position="right" placeholder="管理员代录时填写" />
          </el-form-item>
          <el-form-item label="报销分类">
            <el-select v-model="form.category">
              <el-option v-for="category in CATEGORIES" :key="category" :label="category" :value="category" />
            </el-select>
          </el-form-item>
          <el-form-item label="金额（元）" prop="amount">
            <el-input-number v-model="form.amount" :min="0" :precision="2" :step="100" controls-position="right" />
          </el-form-item>
          <el-form-item label="费用发生日期" prop="occurredDate">
            <el-date-picker v-model="form.occurredDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
          </el-form-item>
          <el-form-item label="事由/费用说明" class="employee-form-span">
            <el-input v-model="form.reason" type="textarea" :rows="2" maxlength="500" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRecord">{{ editingId ? '保存记录' : '提交报销' }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>
