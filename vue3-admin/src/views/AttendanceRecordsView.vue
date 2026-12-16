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
  ElPagination,
  ElTable,
  ElTableColumn,
} from 'element-plus'
import { employeeApi } from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()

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
const searchStartDate = ref('')
const searchEndDate = ref('')

const editOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive({
  staffId: null,
  workDate: null,
  checkIn: null,
  checkOut: null,
  remark: '',
})

const formRules = {
  workDate: [{ required: true, message: '请选择考勤日期', trigger: 'change' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.attendancePage({
      current: page,
      size: pageSize,
      staffId: searchStaffId.value ?? undefined,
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
  searchStartDate.value = ''
  searchEndDate.value = ''
  loadPage(1)
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    staffId: null,
    workDate: null,
    checkIn: null,
    checkOut: null,
    remark: '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    staffId: row.staffId ?? null,
    workDate: row.workDate || null,
    checkIn: row.checkIn || null,
    checkOut: row.checkOut || null,
    remark: row.remark || '',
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
      workDate: form.workDate || null,
      checkIn: form.checkIn || null,
      checkOut: form.checkOut || null,
      remark: form.remark.trim() || null,
    }
    if (editingId.value) {
      await employeeApi.updateAttendance(editingId.value, payload)
      ElMessage.success('考勤记录已更新')
    } else {
      await employeeApi.createAttendance(payload)
      ElMessage.success(auth.userType === 'ADMIN' ? '考勤补录成功，已生效' : '补卡已提交，等待 leader 审批')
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
      `确定${actionText}职员 ${row.staffName || row.staffId} 在 ${formatDate(row.workDate)} 的补卡申请吗？`,
      `${actionText}考勤补卡`,
      { confirmButtonText: actionText, cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.auditAttendance(row.id, status)
    ElMessage.success(`补卡已${actionText}`)
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function deleteRecord(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除员工 ${row.staffName || row.staffId} 在 ${formatDate(row.workDate)} 的考勤记录吗？`,
      '删除考勤记录',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  errorMessage.value = ''
  try {
    await employeeApi.deleteAttendance(row.id)
    ElMessage.success('考勤记录已删除')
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
        <span class="eyebrow">ATTENDANCE RECORDS</span>
        <h1>考勤记录</h1>
        <p>职员仅显示自己的打卡记录；leader 可见本部门记录并审批补卡；管理员补录直接生效，职员补录需 leader 审批通过后才计入员工状态。</p>
      </div>
      <el-button type="primary" @click="openCreate">补录考勤</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>记录总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>打卡来源</span><strong>NFC 待接入</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>打卡明细</h2>
          <p>按考勤日期倒序排列；支持按职员 ID 与日期区间筛选。</p>
        </div>
        <div class="inline-search">
          <el-input-number v-model="searchStaffId" :min="1" controls-position="right" placeholder="职员 ID" />
          <el-date-picker v-model="searchStartDate" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <el-date-picker v-model="searchEndDate" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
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
          <el-table-column label="考勤日期" width="110">
            <template #default="{ row }">{{ formatDate(row.workDate) }}</template>
          </el-table-column>
          <el-table-column label="上班打卡" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.checkIn) }}</template>
          </el-table-column>
          <el-table-column label="下班打卡" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.checkOut) }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTagType[row.status] || 'info'">
                {{ statusLabel[row.status] || row.status || '—' }}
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
            <el-empty description="暂无考勤记录" />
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

    <el-dialog v-model="editOpen" :title="editingId ? '编辑考勤' : '补录考勤'" width="640px" destroy-on-close>
      <el-alert
        title="职员提交时归属自动为本人，进入待审批，需 leader 审批通过后才影响员工状态；管理员补录直接生效，需填写职员 ID。同一职员每日仅一条考勤记录，被驳回后职员可重新提交。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="职员 ID（职员端留空）">
            <el-input-number v-model="form.staffId" :min="1" controls-position="right" placeholder="管理员补录时填写" />
          </el-form-item>
          <el-form-item label="考勤日期" prop="workDate">
            <el-date-picker v-model="form.workDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
          </el-form-item>
          <el-form-item label="上班打卡">
            <el-date-picker
              v-model="form.checkIn"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择上班打卡时间"
            />
          </el-form-item>
          <el-form-item label="下班打卡">
            <el-date-picker
              v-model="form.checkOut"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择下班打卡时间"
            />
          </el-form-item>
          <el-form-item label="备注" class="employee-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" placeholder="补卡原因、异常说明" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRecord">{{ editingId ? '保存记录' : '创建记录' }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>
