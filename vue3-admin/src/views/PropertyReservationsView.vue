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
  ElImage,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { propertyApi } from '../api'
import ReservationTopologyGraph from '../components/ReservationTopologyGraph.vue'

const statusOptions = [
  { value: 'UNPUBLISHED', label: '未发布', type: 'info' },
  { value: 'RESERVING', label: '预定中', type: 'warning' },
  { value: 'PRODUCING', label: '制作中', type: 'primary' },
  { value: 'FINAL_PAYMENT', label: '结尾款', type: 'danger' },
  { value: 'COMPLETED', label: '完结', type: 'success' },
]
const statusLabels = Object.fromEntries(statusOptions.map((item) => [item.value, item.label]))
const statusTypes = Object.fromEntries(statusOptions.map((item) => [item.value, item.type]))

const records = ref([])
const staffOptions = ref([])
const loading = ref(false)
const saving = ref(false)
const uploadingImage = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const statusFilter = ref('')

const dialogOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(emptyForm())

const statusDialogOpen = ref(false)
const statusTarget = ref(null)
const statusForm = reactive({ status: '', remark: '' })

const logDialogOpen = ref(false)
const logTarget = ref(null)
const logs = ref([])
const logsLoading = ref(false)

const graphOpen = ref(false)
const graphKey = ref(0)

const visibleRecords = computed(() => records.value.filter((item) => {
  const kw = keyword.value.trim().toLowerCase()
  const matchesKeyword = !kw
    || item.name?.toLowerCase().includes(kw)
    || item.customer?.toLowerCase().includes(kw)
    || item.contact?.toLowerCase().includes(kw)
    || item.description?.toLowerCase().includes(kw)
  const matchesStatus = !statusFilter.value || item.status === statusFilter.value
  return matchesKeyword && matchesStatus
}))

const summary = computed(() => {
  const pending = records.value.filter((item) => item.status !== 'COMPLETED').length
  const completed = records.value.filter((item) => item.status === 'COMPLETED').length
  const totalAmount = records.value.reduce((sum, item) => sum + Number(item.totalAmount || 0), 0)
  return { total: records.value.length, pending, completed, totalAmount }
})

const formRules = {
  name: [{ required: true, whitespace: true, message: '请输入预定物品名称', trigger: 'blur' }],
}

function emptyForm() {
  return {
    name: '',
    imageUrl: '',
    customer: '',
    contact: '',
    status: 'UNPUBLISHED',
    totalAmount: 0,
    depositAmount: null,
    startDate: '',
    expectedDate: '',
    ownerStaffId: null,
    description: '',
    remark: '',
    sortOrder: 0,
  }
}

function statusText(status) {
  return statusLabels[status] || status || '—'
}

function statusType(status) {
  return statusTypes[status] || 'info'
}

function staffName(id) {
  if (id == null) return '—'
  return staffOptions.value.find((staff) => staff.id === id)?.name || '—'
}

function formatMoney(value) {
  if (value == null) return '—'
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(Number(value || 0))
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

function resolveImageUrl(value) {
  if (!value) return ''
  const text = String(value).trim()
  if (/^https?:\/\//i.test(text)) return text
  if (text.startsWith('/public/')) {
    const baseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin
    return `${new URL(baseUrl, window.location.origin).origin}${text}`
  }
  return text
}

async function uploadImage(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 5_000_000) {
    errorMessage.value = '物品图片不能超过 5 MB'
    ElMessage.error(errorMessage.value)
    return
  }
  const data = new FormData()
  data.append('file', file)
  uploadingImage.value = true
  errorMessage.value = ''
  try {
    form.imageUrl = await propertyApi.uploadReservationImage(data)
    ElMessage.success('图片上传成功')
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    uploadingImage.value = false
  }
}

function actionText(action) {
  return ({ CREATE: '创建', UPDATE: '更新', STATUS: '状态流转' })[action] || action || '—'
}

function actionType(action) {
  if (action === 'STATUS') return 'warning'
  if (action === 'CREATE') return 'success'
  return 'info'
}

function statusChangeText(log) {
  if (log.statusBefore === log.statusAfter) {
    return log.statusAfter ? statusText(log.statusAfter) : '—'
  }
  return `${log.statusBefore ? statusText(log.statusBefore) : '—'} → ${log.statusAfter ? statusText(log.statusAfter) : '—'}`
}

async function loadPage() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [rows, staff] = await Promise.all([
      propertyApi.reservationList(),
      propertyApi.staffOptions(),
    ])
    records.value = rows || []
    staffOptions.value = staff || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(item) {
  editingId.value = item.id
  Object.assign(form, {
    name: item.name || '',
    imageUrl: item.imageUrl || '',
    customer: item.customer || '',
    contact: item.contact || '',
    status: item.status || 'UNPUBLISHED',
    totalAmount: Number(item.totalAmount || 0),
    depositAmount: item.depositAmount == null ? null : Number(item.depositAmount),
    startDate: item.startDate ? String(item.startDate).slice(0, 10) : '',
    expectedDate: item.expectedDate ? String(item.expectedDate).slice(0, 10) : '',
    ownerStaffId: item.ownerStaffId ?? null,
    description: item.description || '',
    remark: item.remark || '',
    sortOrder: item.sortOrder ?? 0,
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function saveReservation() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.startDate && form.expectedDate && form.expectedDate < form.startDate) {
    ElMessage.warning('预计交付日期不能早于开始日期')
    return
  }
  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      name: form.name.trim(),
      imageUrl: form.imageUrl.trim() || null,
      customer: form.customer.trim() || null,
      contact: form.contact.trim() || null,
      status: editingId.value ? undefined : form.status,
      totalAmount: Number(form.totalAmount || 0),
      depositAmount: form.depositAmount == null ? null : Number(form.depositAmount),
      startDate: form.startDate || null,
      expectedDate: form.expectedDate || null,
      ownerStaffId: form.ownerStaffId || null,
      description: form.description.trim() || null,
      remark: form.remark.trim() || null,
      sortOrder: Number(form.sortOrder || 0),
    }
    if (editingId.value) {
      await propertyApi.updateReservation(editingId.value, payload)
      ElMessage.success('预定项已更新')
    } else {
      await propertyApi.createReservation(payload)
      ElMessage.success('预定项创建成功')
    }
    dialogOpen.value = false
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openStatusDialog(item) {
  statusTarget.value = item
  statusForm.status = item.status || 'UNPUBLISHED'
  statusForm.remark = ''
  statusDialogOpen.value = true
}

async function saveStatus() {
  if (!statusTarget.value) return
  saving.value = true
  errorMessage.value = ''
  try {
    await propertyApi.updateReservationStatus(statusTarget.value.id, {
      status: statusForm.status,
      remark: statusForm.remark.trim() || null,
    })
    ElMessage.success('预定状态已更新')
    statusDialogOpen.value = false
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function deleteReservation(item) {
  try {
    await ElMessageBox.confirm(
      `确认删除预定项“${item.name}”？删除后不可恢复。`,
      '删除预定项',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  errorMessage.value = ''
  try {
    await propertyApi.deleteReservation(item.id)
    ElMessage.success('预定项已删除')
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  }
}

async function openLogs(item) {
  logTarget.value = item
  logs.value = []
  logDialogOpen.value = true
  logsLoading.value = true
  try {
    const result = await propertyApi.reservationLogs(item.id, { current: 1, size: 50 })
    logs.value = result?.records || []
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    logsLoading.value = false
  }
}

function showTopology() {
  graphKey.value += 1
  graphOpen.value = true
}

onMounted(loadPage)
</script>

<template>
  <section class="page-section property-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · RESERVATIONS</span>
        <h1>预定管理</h1>
        <p>追踪预定物品从发布、制作到结尾款、完结的状态流转，并通过拓扑图查看状态分布。</p>
      </div>
      <div class="heading-actions">
        <el-button plain @click="showTopology">状态追踪拓扑图</el-button>
        <el-button type="primary" @click="openCreate">新增预定</el-button>
      </div>
    </div>

    <div class="stats-row reservation-stats">
      <el-card shadow="never" class="mini-stat"><span>预定项总数</span><strong>{{ summary.total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>未完结</span><strong>{{ summary.pending }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>已完结</span><strong>{{ summary.completed }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>总金额合计</span><strong>{{ formatMoney(summary.totalAmount) }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel property-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>预定清单</h2>
          <p>状态流转为：未发布 → 预定中 → 制作中 → 结尾款 → 完结；已完结的预定不能再变更状态。</p>
        </div>
        <div class="inline-search">
          <el-input v-model="keyword" clearable placeholder="搜索物品、客户或说明" />
          <el-select v-model="statusFilter" clearable placeholder="全部状态" class="status-select">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button plain :loading="loading" @click="loadPage">刷新</el-button>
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
        <el-table height="100%" :data="visibleRecords" row-key="id" stripe v-loading="loading">
          <el-table-column label="图片" width="82">
            <template #default="{ row }">
              <el-image
                v-if="row.imageUrl"
                :src="resolveImageUrl(row.imageUrl)"
                :preview-src-list="[resolveImageUrl(row.imageUrl)]"
                preview-teleported
                fit="cover"
                class="reservation-thumb"
              >
                <template #error>
                  <span class="thumb-placeholder">失效</span>
                </template>
              </el-image>
              <span v-else class="thumb-placeholder">无图</span>
            </template>
          </el-table-column>
          <el-table-column label="预定物品" min-width="200">
            <template #default="{ row }">
              <div class="reservation-name">{{ row.name }}</div>
            </template>
          </el-table-column>
          <el-table-column label="客户 / 联系方式" min-width="150">
            <template #default="{ row }">
              <div class="stack-cell">
                <span>{{ row.customer || '—' }}</span>
                <small>{{ row.contact || '—' }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="总金额 / 定金" min-width="150">
            <template #default="{ row }">
              <div class="stack-cell">
                <strong class="amount-strong">{{ formatMoney(row.totalAmount) }}</strong>
                <small>定金 {{ row.depositAmount == null ? '—' : formatMoney(row.depositAmount) }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="负责人" width="110">
            <template #default="{ row }">{{ staffName(row.ownerStaffId) }}</template>
          </el-table-column>
          <el-table-column label="日期周期" min-width="200">
            <template #default="{ row }">
              {{ formatDate(row.startDate) }} ~ {{ formatDate(row.expectedDate) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" min-width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status !== 'COMPLETED'"
                link
                type="warning"
                @click="openStatusDialog(row)"
              >流转</el-button>
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link @click="openLogs(row)">日志</el-button>
              <el-button link type="danger" @click="deleteReservation(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无预定项" />
          </template>
        </el-table>
      </div>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑预定项' : '新增预定项'"
      width="760px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="property-form-grid">
          <el-form-item label="预定物品名称" prop="name">
            <el-input v-model="form.name" maxlength="150" show-word-limit />
          </el-form-item>
          <el-form-item v-if="!editingId" label="初始状态">
            <el-select v-model="form.status">
              <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="editingId" label="当前状态">
            <el-tag :type="statusType(form.status)">{{ statusText(form.status) }}</el-tag>
            <span class="readonly-tip">状态请通过“流转”操作变更</span>
          </el-form-item>
          <el-form-item label="物品图片" class="property-form-span">
            <div class="image-editor">
              <div class="image-preview">
                <img v-if="form.imageUrl" :src="resolveImageUrl(form.imageUrl)" alt="物品图片预览" />
                <span v-else>暂无图片</span>
              </div>
              <div class="image-editor-body">
                <div class="image-input-row">
                  <el-input
                    v-model="form.imageUrl"
                    maxlength="1000"
                    clearable
                    placeholder="粘贴外部图片链接，或点击上传本地图片"
                  />
                  <label class="image-upload">
                    <el-button plain :loading="uploadingImage">上传图片</el-button>
                    <input type="file" accept="image/png,image/jpeg,image/gif" @change="uploadImage" />
                  </label>
                  <el-button v-if="form.imageUrl" link type="danger" @click="form.imageUrl = ''">清除</el-button>
                </div>
                <p class="image-tip">支持 PNG、JPG、GIF，上传大小不超过 5 MB，保存至后端 java-custom/public/images。</p>
              </div>
            </div>
          </el-form-item>
          <el-form-item label="客户 / 预定方">
            <el-input v-model="form.customer" maxlength="100" />
          </el-form-item>
          <el-form-item label="联系方式">
            <el-input v-model="form.contact" maxlength="64" />
          </el-form-item>
          <el-form-item label="总金额">
            <el-input-number v-model="form.totalAmount" :min="0" :precision="2" :step="100" controls-position="right" />
          </el-form-item>
          <el-form-item label="定金">
            <el-input-number v-model="form.depositAmount" :min="0" :precision="2" :step="100" controls-position="right" placeholder="可选" />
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
          <el-form-item label="预计交付日期">
            <el-date-picker
              v-model="form.expectedDate"
              type="date"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              placeholder="选择预计交付日期"
            />
          </el-form-item>
          <el-form-item label="负责人">
            <el-select v-model="form.ownerStaffId" clearable filterable placeholder="选择职员">
              <el-option
                v-for="staff in staffOptions"
                :key="staff.id"
                :label="`${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}`"
                :value="staff.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="排序">
            <el-input-number v-model="form.sortOrder" :min="0" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item label="说明" class="property-form-span">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
          </el-form-item>
          <el-form-item label="备注" class="property-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="1000" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveReservation">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="statusDialogOpen" title="预定状态流转" width="520px" destroy-on-close>
      <div v-if="statusTarget" class="status-target">
        <strong>{{ statusTarget.name }}</strong>
        <el-tag :type="statusType(statusTarget.status)">{{ statusText(statusTarget.status) }}</el-tag>
      </div>
      <el-form label-position="top">
        <el-form-item label="流转到状态">
          <el-select v-model="statusForm.status">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="流转备注">
          <el-input
            v-model="statusForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="可选，记录本次状态流转说明"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveStatus">确认流转</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="logDialogOpen"
      :title="`跟踪日志 · ${logTarget?.name || ''}`"
      width="780px"
      destroy-on-close
    >
      <el-table :data="logs" size="small" v-loading="logsLoading">
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="96">
          <template #default="{ row }">
            <el-tag size="small" :type="actionType(row.action)">{{ actionText(row.action) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态变化" min-width="170">
          <template #default="{ row }">{{ statusChangeText(row) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.operatorUsername || '—' }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无操作记录" :image-size="60" />
        </template>
      </el-table>
    </el-dialog>

    <el-dialog v-model="graphOpen" title="预定状态追踪拓扑图" width="min(1300px, 96vw)" top="4vh" destroy-on-close>
      <ReservationTopologyGraph v-if="graphOpen" :key="graphKey" :items="records" />
    </el-dialog>
  </section>
</template>

<style scoped>
.property-page { min-width: 0; }
.heading-actions { display: flex; gap: 10px; }
.reservation-stats { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.property-table-card { min-width: 0; }
.property-table-wrap { width: 100%; overflow-x: auto; }
.reservation-name { color: #23334e; font-size: 13px; font-weight: 600; }
.reservation-thumb { display: inline-block; width: 44px; height: 44px; overflow: hidden; border: 1px solid #e6ecf4; border-radius: 9px; background: #f7f9fc; vertical-align: middle; }
.thumb-placeholder { display: inline-flex; width: 44px; height: 44px; align-items: center; justify-content: center; border: 1px dashed #dde5ef; border-radius: 9px; color: #5b6779; font-size: 11px; vertical-align: middle; }
.image-editor { display: flex; align-items: flex-start; gap: 14px; width: 100%; }
.image-preview { display: flex; width: 92px; height: 92px; flex: 0 0 92px; align-items: center; justify-content: center; overflow: hidden; border: 1px dashed #dbe3ee; border-radius: 12px; background: #f7f9fc; color: #5b6779; font-size: 11.5px; }
.image-preview img { width: 100%; height: 100%; object-fit: cover; }
.image-editor-body { display: flex; flex: 1; flex-direction: column; gap: 8px; min-width: 0; }
.image-input-row { display: flex; align-items: center; gap: 8px; }
.image-input-row :deep(.el-input) { flex: 1; }
.image-upload { position: relative; flex-shrink: 0; }
.image-upload input { position: absolute; inset: 0; width: 100%; opacity: 0; cursor: pointer; }
.image-tip { margin: 0; color: #5b6779; font-size: 11.5px; line-height: 1.55; }
.stack-cell { display: grid; gap: 4px; }
.stack-cell small, .property-table-card small { color: #5b6779; font-size: 11.5px; }
.amount-strong { color: #1d7a59; font-weight: 600; font-variant-numeric: tabular-nums; }
.property-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 20px; }
.property-form-grid :deep(.el-select), .property-form-grid :deep(.el-input-number), .property-form-grid :deep(.el-date-editor) { width: 100%; }
.property-form-span { grid-column: 1 / -1; }
.readonly-tip { margin-left: 10px; color: #8a94a6; font-size: 12px; }
.property-alert { margin-bottom: 16px; }
.status-select { width: 130px; }
.status-target { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; padding: 12px 14px; border: 1px solid #e6ecf4; border-radius: 10px; background: #f8fafc; }
.status-target strong { color: #23334e; font-size: 13px; }

@media (max-width: 1000px) {
  .reservation-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

@media (max-width: 760px) {
  .heading-actions { flex-wrap: wrap; }
  .property-form-grid { grid-template-columns: 1fr; }
  .property-form-span { grid-column: auto; }
  .property-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
  .property-page :deep(.inline-search) { flex-wrap: wrap; }
}
</style>
