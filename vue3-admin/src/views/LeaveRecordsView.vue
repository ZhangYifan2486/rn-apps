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

const LEAVE_TYPES = ['事假', '病假', '年假', '调休', '婚假', '产假', '其他']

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
  leaveType: '事假',
  startTime: null,
  endTime: null,
  reason: '',
})

const formRules = {
  leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.leavePage({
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

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    staffId: null,
    leaveType: '事假',
    startTime: null,
    endTime: null,
    reason: '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    staffId: row.staffId ?? null,
    leaveType: row.leaveType || '事假',
    startTime: row.startTime || null,
    endTime: row.endTime || null,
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
      leaveType: form.leaveType,
      startTime: form.startTime || null,
      endTime: form.endTime || null,
      reason: form.reason.trim() || null,
    }
    if (editingId.value) {
      await employeeApi.updateLeave(editingId.value, payload)
      ElMessage.success('请假记录已更新')
    } else {
      await employeeApi.createLeave(payload)
      ElMessage.success('请假已提交，等待审批')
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
      `确定${actionText}职员 ${row.staffName || row.staffId} 的${row.leaveType}申请吗？`,
      `${actionText}请假`,
      { confirmButtonText: actionText, cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.auditLeave(row.id, status)
    ElMessage.success(`请假已${actionText}`)
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function deleteRecord(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除职员 ${row.staffName || row.staffId} 的${row.leaveType}记录吗？`,
      '删除请假记录',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.deleteLeave(row.id)
    ElMessage.success('请假记录已删除')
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
        <span class="eyebrow">LEAVE MANAGEMENT</span>
        <h1>请假管理</h1>
        <p>职员提交的请假申请进入待审批；仅已通过的请假会影响员工状态。职员仅见自己的申请，leader 可见并审批本部门申请，管理员可查看全部。</p>
      </div>
      <el-button type="primary" @click="openCreate">提交请假</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>记录总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>审批权限</span><strong>管理员 / leader</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>请假申请</h2>
          <p>按提交时间倒序；支持按职员 ID、审批状态与开始时间区间筛选。</p>
        </div>
        <div class="inline-search">
          <el-input-number v-model="searchStaffId" :min="1" controls-position="right" placeholder="职员 ID" />
          <el-select v-model="searchStatus" clearable placeholder="审批状态">
            <el-option v-for="option in STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-date-picker v-model="searchStartDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期起" />
          <el-date-picker v-model="searchEndDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期止" />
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
          <el-table-column prop="leaveType" label="类型" width="80" />
          <el-table-column label="开始时间" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
          </el-table-column>
          <el-table-column label="结束时间" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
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
            <el-empty description="暂无请假记录" />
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

    <el-dialog v-model="editOpen" :title="editingId ? '编辑请假' : '提交请假'" width="640px" destroy-on-close>
      <el-alert
        title="职员提交时归属自动为本人；管理员代录需填写职员 ID。新记录进入待审批状态。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="职员 ID（职员端留空）">
            <el-input-number v-model="form.staffId" :min="1" controls-position="right" placeholder="管理员代录时填写" />
          </el-form-item>
          <el-form-item label="请假类型" prop="leaveType">
            <el-select v-model="form.leaveType">
              <el-option v-for="type in LEAVE_TYPES" :key="type" :label="type" :value="type" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始时间" prop="startTime">
            <el-date-picker
              v-model="form.startTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择开始时间"
            />
          </el-form-item>
          <el-form-item label="结束时间" prop="endTime">
            <el-date-picker
              v-model="form.endTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择结束时间"
            />
          </el-form-item>
          <el-form-item label="事由" class="employee-form-span">
            <el-input v-model="form.reason" type="textarea" :rows="2" maxlength="500" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRecord">{{ editingId ? '保存记录' : '提交申请' }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>
