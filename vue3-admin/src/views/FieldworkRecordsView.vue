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
  location: '',
  startTime: null,
  endTime: null,
  reason: '',
})

const formRules = {
  workDate: [{ required: true, message: '请选择外勤日期', trigger: 'change' }],
  location: [{ required: true, whitespace: true, message: '请输入外勤地点', trigger: 'blur' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.fieldworkPage({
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
    location: '',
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
    workDate: row.workDate || null,
    location: row.location || '',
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
      workDate: form.workDate || null,
      location: form.location.trim(),
      startTime: form.startTime || null,
      endTime: form.endTime || null,
      reason: form.reason.trim() || null,
    }
    if (editingId.value) {
      await employeeApi.updateFieldwork(editingId.value, payload)
      ElMessage.success('外勤记录已更新')
    } else {
      await employeeApi.createFieldwork(payload)
      ElMessage.success('外勤记录已创建')
    }
    editOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function deleteRecord(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除职员 ${row.staffName || row.staffId} 在 ${formatDate(row.workDate)} 的外勤记录吗？`,
      '删除外勤记录',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.deleteFieldwork(row.id)
    ElMessage.success('外勤记录已删除')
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
        <span class="eyebrow">FIELD WORK</span>
        <h1>外勤管理</h1>
        <p>登记外出办公的地点与起止时间；职员登录仅见自己的外勤记录。</p>
      </div>
      <el-button type="primary" @click="openCreate">登记外勤</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>记录总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>外勤登记</span><strong>按日填写</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>外勤明细</h2>
          <p>按提交时间倒序；支持按职员 ID 与外勤日期区间筛选。</p>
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
          <el-table-column label="外勤日期" width="110">
            <template #default="{ row }">{{ formatDate(row.workDate) }}</template>
          </el-table-column>
          <el-table-column prop="location" label="地点" min-width="150">
            <template #default="{ row }">{{ row.location || '—' }}</template>
          </el-table-column>
          <el-table-column label="开始时间" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
          </el-table-column>
          <el-table-column label="结束时间" min-width="140">
            <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="150">
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="deleteRecord(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无外勤记录" />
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

    <el-dialog v-model="editOpen" :title="editingId ? '编辑外勤' : '登记外勤'" width="640px" destroy-on-close>
      <el-alert
        title="职员提交时归属自动为本人；管理员代录需填写职员 ID。起止时间选填，结束不能早于开始。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="职员 ID（职员端留空）">
            <el-input-number v-model="form.staffId" :min="1" controls-position="right" placeholder="管理员代录时填写" />
          </el-form-item>
          <el-form-item label="外勤日期" prop="workDate">
            <el-date-picker v-model="form.workDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
          </el-form-item>
          <el-form-item label="地点" prop="location">
            <el-input v-model="form.location" maxlength="255" placeholder="外勤地点" />
          </el-form-item>
          <el-form-item label="开始时间">
            <el-date-picker
              v-model="form.startTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择开始时间"
            />
          </el-form-item>
          <el-form-item label="结束时间">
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
        <el-button type="primary" :loading="saving" @click="saveRecord">{{ editingId ? '保存记录' : '创建记录' }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>
