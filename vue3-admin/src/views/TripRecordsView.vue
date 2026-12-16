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
  destination: '',
  startDate: null,
  endDate: null,
  reason: '',
})

const formRules = {
  destination: [{ required: true, whitespace: true, message: '请输入出差目的地', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await employeeApi.tripPage({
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

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    staffId: null,
    destination: '',
    startDate: null,
    endDate: null,
    reason: '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    staffId: row.staffId ?? null,
    destination: row.destination || '',
    startDate: row.startDate || null,
    endDate: row.endDate || null,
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
      destination: form.destination.trim(),
      startDate: form.startDate || null,
      endDate: form.endDate || null,
      reason: form.reason.trim() || null,
    }
    if (editingId.value) {
      await employeeApi.updateTrip(editingId.value, payload)
      ElMessage.success('出差记录已更新')
    } else {
      await employeeApi.createTrip(payload)
      ElMessage.success('出差记录已创建')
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
      `确定删除职员 ${row.staffName || row.staffId} 前往 ${row.destination} 的出差记录吗？`,
      '删除出差记录',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await employeeApi.deleteTrip(row.id)
    ElMessage.success('出差记录已删除')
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
        <span class="eyebrow">BUSINESS TRIPS</span>
        <h1>出差管理</h1>
        <p>登记出差目的地与起止日期；职员登录仅见自己的出差记录。</p>
      </div>
      <el-button type="primary" @click="openCreate">登记出差</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>记录总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页记录</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>出行提醒</span><strong>注意安全</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>出差明细</h2>
          <p>按提交时间倒序；支持按职员 ID 与出差开始日期区间筛选。</p>
        </div>
        <div class="inline-search">
          <el-input-number v-model="searchStaffId" :min="1" controls-position="right" placeholder="职员 ID" />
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
          <el-table-column prop="destination" label="目的地" min-width="150">
            <template #default="{ row }">{{ row.destination || '—' }}</template>
          </el-table-column>
          <el-table-column label="开始日期" width="110">
            <template #default="{ row }">{{ formatDate(row.startDate) }}</template>
          </el-table-column>
          <el-table-column label="结束日期" width="110">
            <template #default="{ row }">{{ formatDate(row.endDate) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="160">
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="deleteRecord(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无出差记录" />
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

    <el-dialog v-model="editOpen" :title="editingId ? '编辑出差' : '登记出差'" width="640px" destroy-on-close>
      <el-alert
        title="职员提交时归属自动为本人；管理员代录需填写职员 ID。结束日期不能早于开始日期。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="职员 ID（职员端留空）">
            <el-input-number v-model="form.staffId" :min="1" controls-position="right" placeholder="管理员代录时填写" />
          </el-form-item>
          <el-form-item label="目的地" prop="destination">
            <el-input v-model="form.destination" maxlength="255" placeholder="出差目的地" />
          </el-form-item>
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" placeholder="选择开始日期" />
          </el-form-item>
          <el-form-item label="结束日期" prop="endDate">
            <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" placeholder="选择结束日期" />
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
