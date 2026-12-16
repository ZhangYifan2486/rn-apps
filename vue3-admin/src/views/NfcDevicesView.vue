<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDatePicker,
  ElDescriptions,
  ElDescriptionsItem,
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
import { nfcDeviceApi, propertyApi } from '../api'

const STATUS_OPTIONS = [
  { value: 'unissued', label: '未发放' },
  { value: 'issued_to_staff', label: '员工持有' },
  { value: 'issued_to_visitor', label: '访客持有' },
  { value: 'recycled', label: '已回收' },
  { value: 'disabled', label: '已禁用' },
]

const statusLabel = computed(() => Object.fromEntries(STATUS_OPTIONS.map((option) => [option.value, option.label])))

function statusTagType(status) {
  if (status === 'issued_to_staff') return 'success'
  if (status === 'issued_to_visitor') return 'warning'
  if (status === 'disabled') return 'danger'
  return 'info'
}

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')

const searchSn = ref('')
const searchStatus = ref('')
const searchVisitorId = ref(null)
const searchFromEmployer = ref(null)

const detailOpen = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const editOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive({
  sn: '',
  mac: '',
  visitorId: null,
  fromEmployer: null,
  status: 'unissued',
  startTime: null,
  endTime: null,
})

const issueStaffOpen = ref(false)
const issueStaffSaving = ref(false)
const staffOptions = ref([])
const staffOptionsLoading = ref(false)
const issueStaffFormRef = ref()
const issueStaffForm = reactive({
  sn: '',
  staffId: null,
  mac: '',
  startTime: null,
  endTime: null,
})

const issueVisitorOpen = ref(false)
const issueVisitorSaving = ref(false)
const issueVisitorFormRef = ref()
const issueVisitorForm = reactive({
  deviceId: null,
  visitorId: null,
  startTime: null,
  endTime: null,
})

const currentPageIssuedCount = computed(() => records.value.filter((row) => row.status === 'issued_to_staff' || row.status === 'issued_to_visitor').length)

const formRules = {
  sn: [{ required: true, whitespace: true, message: '请输入设备序列号', trigger: 'blur' }],
}

const issueStaffRules = {
  sn: [{ required: true, whitespace: true, message: '请输入设备序列号', trigger: 'blur' }],
  staffId: [{ required: true, message: '请选择目标员工', trigger: 'change' }],
}

const issueVisitorRules = {
  deviceId: [{ required: true, message: '请输入设备 ID', trigger: 'blur' }],
  visitorId: [{ required: true, message: '请输入访客 ID', trigger: 'blur' }],
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await nfcDeviceApi.page({
      current: page,
      size: pageSize,
      sn: searchSn.value.trim() || undefined,
      status: searchStatus.value || undefined,
      visitorId: searchVisitorId.value ?? undefined,
      fromEmployer: searchFromEmployer.value ?? undefined,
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
  searchSn.value = ''
  searchStatus.value = ''
  searchVisitorId.value = null
  searchFromEmployer.value = null
  loadPage(1)
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

async function openDetail(row) {
  detailLoading.value = true
  detail.value = null
  detailOpen.value = true
  try {
    detail.value = await nfcDeviceApi.get(row.id)
  } catch (error) {
    errorMessage.value = error.message
    detailOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    sn: '',
    mac: '',
    visitorId: null,
    fromEmployer: null,
    status: 'unissued',
    startTime: null,
    endTime: null,
  })
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    sn: row.sn || '',
    mac: row.mac || '',
    visitorId: row.visitorId ?? null,
    fromEmployer: row.fromEmployer ?? null,
    status: row.status || 'unissued',
    startTime: row.startTime || null,
    endTime: row.endTime || null,
  })
  errorMessage.value = ''
  editOpen.value = true
}

async function saveDevice() {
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
      sn: form.sn.trim(),
      mac: form.mac.trim() || null,
      visitorId: form.visitorId ?? null,
      fromEmployer: form.fromEmployer ?? null,
      status: form.status || null,
      startTime: form.startTime || null,
      endTime: form.endTime || null,
    }
    if (editingId.value) {
      await nfcDeviceApi.update(editingId.value, payload)
      ElMessage.success('设备已更新')
    } else {
      await nfcDeviceApi.create(payload)
      ElMessage.success('设备已新增')
    }
    editOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function openIssueStaff(row) {
  Object.assign(issueStaffForm, {
    sn: row?.sn || '',
    staffId: null,
    mac: row?.mac || '',
    startTime: null,
    endTime: null,
  })
  errorMessage.value = ''
  issueStaffOpen.value = true
  if (!staffOptions.value.length) {
    staffOptionsLoading.value = true
    try {
      staffOptions.value = await propertyApi.staffOptions() || []
    } catch {
      staffOptions.value = []
    } finally {
      staffOptionsLoading.value = false
    }
  }
}

async function submitIssueStaff() {
  if (!issueStaffFormRef.value) return
  try {
    await issueStaffFormRef.value.validate()
  } catch {
    return
  }
  issueStaffSaving.value = true
  errorMessage.value = ''
  try {
    await nfcDeviceApi.issueToStaff({
      staffId: issueStaffForm.staffId,
      sn: issueStaffForm.sn.trim(),
      mac: issueStaffForm.mac.trim() || null,
      startTime: issueStaffForm.startTime || null,
      endTime: issueStaffForm.endTime || null,
    })
    ElMessage.success('已发放给员工')
    issueStaffOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    issueStaffSaving.value = false
  }
}

function openIssueVisitor(row) {
  Object.assign(issueVisitorForm, {
    deviceId: row?.id ?? null,
    visitorId: null,
    startTime: row?.startTime || null,
    endTime: row?.endTime || null,
  })
  errorMessage.value = ''
  issueVisitorOpen.value = true
}

async function submitIssueVisitor() {
  if (!issueVisitorFormRef.value) return
  try {
    await issueVisitorFormRef.value.validate()
  } catch {
    return
  }
  issueVisitorSaving.value = true
  errorMessage.value = ''
  try {
    await nfcDeviceApi.issueToVisitor({
      deviceId: issueVisitorForm.deviceId,
      visitorId: issueVisitorForm.visitorId,
      startTime: issueVisitorForm.startTime || null,
      endTime: issueVisitorForm.endTime || null,
    })
    ElMessage.success('已发放给访客')
    issueVisitorOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    issueVisitorSaving.value = false
  }
}

async function recycleDevice(row) {
  try {
    await ElMessageBox.confirm(
      `确定回收设备“${row.sn || row.id}”吗？回收后将清空访客绑定与有效期，状态变为已回收。`,
      '回收设备',
      { confirmButtonText: '回收', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await nfcDeviceApi.recycle(row.id)
    ElMessage.success('设备已回收')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function disableDevice(row) {
  try {
    await ElMessageBox.confirm(
      `确定禁用设备“${row.sn || row.id}”吗？禁用后读取终端将直接拒绝放行。`,
      '禁用设备',
      { confirmButtonText: '禁用', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await nfcDeviceApi.disable(row.id)
    ElMessage.success('设备已禁用')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function deleteDevice(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除设备“${row.sn || row.id}”吗？删除后不可恢复。`,
      '删除设备',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (dialogAction) {
    if (dialogAction === 'cancel' || dialogAction === 'close') return
    throw dialogAction
  }
  errorMessage.value = ''
  try {
    await nfcDeviceApi.delete(row.id)
    ElMessage.success('设备已删除')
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
        <span class="eyebrow">NFC DEVICES</span>
        <h1>NFC 管理</h1>
        <p>登记 NFC 设备、按 SN / 状态检索，并完成发放、回收、禁用等生命周期操作。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增设备</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>设备总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页设备</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>当前页持有中</span><strong>{{ currentPageIssuedCount }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel nfc-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>设备名册</h2>
          <p>设备状态机：未发放 → 员工/访客持有 → 回收/禁用，非法流转会被后端拒绝。</p>
        </div>
        <div class="inline-search nfc-search">
          <el-input v-model="searchSn" clearable placeholder="序列号 SN" @keyup.enter="loadPage(1)" />
          <el-select v-model="searchStatus" clearable placeholder="设备状态">
            <el-option v-for="option in STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-input-number v-model="searchVisitorId" :min="1" controls-position="right" placeholder="访客 ID" />
          <el-input-number v-model="searchFromEmployer" :min="1" controls-position="right" placeholder="员工 ID" />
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
          <el-table-column prop="sn" label="序列号 SN" min-width="140">
            <template #default="{ row }">{{ row.sn || '—' }}</template>
          </el-table-column>
          <el-table-column prop="mac" label="MAC 地址" min-width="130">
            <template #default="{ row }">{{ row.mac || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTagType(row.status)">
                {{ statusLabel[row.status] || row.status || '—' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="fromEmployer" label="持有员工 ID" width="100">
            <template #default="{ row }">{{ row.fromEmployer ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="visitorId" label="访客 ID" width="90">
            <template #default="{ row }">{{ row.visitorId ?? '—' }}</template>
          </el-table-column>
          <el-table-column label="有效期" min-width="180">
            <template #default="{ row }">
              {{ row.startTime || row.endTime ? `${formatDateTime(row.startTime)} ~ ${formatDateTime(row.endTime)}` : '不限' }}
            </template>
          </el-table-column>
          <el-table-column label="上次读取" min-width="150">
            <template #default="{ row }">{{ formatDateTime(row.lastRead) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="330" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="primary" @click="openIssueStaff(row)">发给员工</el-button>
              <el-button link type="primary" @click="openIssueVisitor(row)">发给访客</el-button>
              <el-button link type="warning" @click="recycleDevice(row)">回收</el-button>
              <el-button link type="danger" @click="disableDevice(row)">禁用</el-button>
              <el-button link type="danger" @click="deleteDevice(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无 NFC 设备记录" />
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

    <el-dialog v-model="detailOpen" title="设备详情" width="720px" destroy-on-close>
      <el-empty v-if="detailLoading" description="正在加载设备资料..." />
      <el-descriptions v-else-if="detail" :column="2" border>
        <el-descriptions-item label="设备 ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="序列号 SN">{{ detail.sn || '—' }}</el-descriptions-item>
        <el-descriptions-item label="MAC 地址">{{ detail.mac || '—' }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusLabel[detail.status] || detail.status }}</el-descriptions-item>
        <el-descriptions-item label="持有员工 ID">{{ detail.fromEmployer ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="访客 ID">{{ detail.visitorId ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="生效时间">{{ formatDateTime(detail.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="失效时间">{{ formatDateTime(detail.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="上次连接">{{ formatDateTime(detail.lastConnect) }}</el-descriptions-item>
        <el-descriptions-item label="上次读取">{{ formatDateTime(detail.lastRead) }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailOpen = false">关闭</el-button>
        <el-button v-if="detail" type="primary" @click="openEdit(detail)">编辑设备</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editOpen" :title="editingId ? '编辑设备' : '新增设备'" width="680px" destroy-on-close>
      <el-alert
        title="状态变更受状态机限制：已回收/已禁用设备不能直接改回已发放，请通过发放操作完成流转。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="序列号 SN" prop="sn">
            <el-input v-model="form.sn" maxlength="255" placeholder="设备唯一序列号" />
          </el-form-item>
          <el-form-item label="MAC 地址">
            <el-input v-model="form.mac" maxlength="255" placeholder="选填" />
          </el-form-item>
          <el-form-item label="设备状态">
            <el-select v-model="form.status" clearable placeholder="留空保持不变">
              <el-option v-for="option in STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="持有员工 ID">
            <el-input-number v-model="form.fromEmployer" :min="1" controls-position="right" placeholder="选填" />
          </el-form-item>
          <el-form-item label="访客 ID">
            <el-input-number v-model="form.visitorId" :min="1" controls-position="right" placeholder="选填" />
          </el-form-item>
          <el-form-item label="生效时间">
            <el-date-picker
              v-model="form.startTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择生效时间"
            />
          </el-form-item>
          <el-form-item label="失效时间">
            <el-date-picker
              v-model="form.endTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择失效时间"
            />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveDevice">{{ editingId ? '保存设备' : '新增设备' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="issueStaffOpen" title="发放给员工" width="640px" destroy-on-close>
      <el-alert
        title="该操作要求当前登录人为保安角色；SN 已存在时按状态机流转，不存在时将自动登记新设备。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="issueStaffFormRef" :model="issueStaffForm" :rules="issueStaffRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="设备序列号 SN" prop="sn">
            <el-input v-model="issueStaffForm.sn" maxlength="255" placeholder="设备序列号" />
          </el-form-item>
          <el-form-item label="目标员工" prop="staffId">
            <el-select v-model="issueStaffForm.staffId" filterable :loading="staffOptionsLoading" placeholder="选择员工">
              <el-option
                v-for="staff in staffOptions"
                :key="staff.id"
                :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
                :value="staff.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="MAC 地址">
            <el-input v-model="issueStaffForm.mac" maxlength="255" placeholder="选填" />
          </el-form-item>
          <el-form-item label="生效时间">
            <el-date-picker
              v-model="issueStaffForm.startTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择生效时间"
            />
          </el-form-item>
          <el-form-item label="失效时间">
            <el-date-picker
              v-model="issueStaffForm.endTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择失效时间"
            />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="issueStaffOpen = false">取消</el-button>
        <el-button type="primary" :loading="issueStaffSaving" @click="submitIssueStaff">确认发放</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="issueVisitorOpen" title="发放给访客" width="640px" destroy-on-close>
      <el-alert
        title="该操作要求设备在当前登录人名下；访客须持有已通过且覆盖当前时段的申请单，读取终端才会放行。"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="issueVisitorFormRef" :model="issueVisitorForm" :rules="issueVisitorRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="设备 ID" prop="deviceId">
            <el-input-number v-model="issueVisitorForm.deviceId" :min="1" controls-position="right" placeholder="设备 ID" />
          </el-form-item>
          <el-form-item label="访客 ID" prop="visitorId">
            <el-input-number v-model="issueVisitorForm.visitorId" :min="1" controls-position="right" placeholder="目标访客 ID" />
          </el-form-item>
          <el-form-item label="生效时间">
            <el-date-picker
              v-model="issueVisitorForm.startTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="留空沿用原有效期"
            />
          </el-form-item>
          <el-form-item label="失效时间">
            <el-date-picker
              v-model="issueVisitorForm.endTime"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="留空沿用原有效期"
            />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="issueVisitorOpen = false">取消</el-button>
        <el-button type="primary" :loading="issueVisitorSaving" @click="submitIssueVisitor">确认发放</el-button>
      </template>
    </el-dialog>
  </section>
</template>
