<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDialog,
  ElDrawer,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { inventoryApi } from '../api'

const inventoryItems = ref([])
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const selectedWarehouse = ref('')
const dialogOpen = ref(false)
const editingId = ref(null)
const formRef = ref()

const adjustDialogOpen = ref(false)
const adjustSaving = ref(false)
const adjustMode = ref('increase')
const adjustTarget = ref(null)
const adjustQuantity = ref(1)
const adjustRemark = ref('')

const logDrawerOpen = ref(false)
const logLoading = ref(false)
const logError = ref('')
const logTarget = ref(null)
const logItems = ref([])

const form = reactive({
  sku: '',
  productName: '',
  spec: '',
  color: '',
  size: '',
  warehouse: '',
  warehouseLocation: '',
  warehouseKeeper: '',
  quantity: 0,
  remark: '',
})

const rules = {
  sku: [{ required: true, whitespace: true, message: '请输入 SKU', trigger: 'blur' }],
  productName: [{ required: true, whitespace: true, message: '请输入商品名', trigger: 'blur' }],
  warehouse: [{ required: true, whitespace: true, message: '请输入仓库名称', trigger: 'blur' }],
  quantity: [{ required: true, message: '请输入库存数量', trigger: 'change' }],
}

const warehouseOptions = computed(() => {
  const names = new Set()
  inventoryItems.value.forEach((item) => {
    if (item.warehouse) names.add(item.warehouse)
  })
  return Array.from(names).sort((a, b) => a.localeCompare(b, 'zh-CN'))
})

const filteredItems = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return inventoryItems.value.filter((item) => {
    if (selectedWarehouse.value && item.warehouse !== selectedWarehouse.value) return false
    if (!kw) return true
    return [
      item.sku,
      item.productName,
      item.spec,
      item.color,
      item.size,
      item.warehouse,
      item.warehouseLocation,
      item.warehouseKeeper,
      item.remark,
    ].some((value) => String(value || '').toLowerCase().includes(kw))
  })
})

const totalQuantity = computed(() => inventoryItems.value.reduce(
  (sum, item) => sum + (Number(item.quantity) || 0),
  0,
))

const adjustDelta = computed(() => {
  const qty = Number(adjustQuantity.value) || 0
  return adjustMode.value === 'increase' ? qty : -qty
})

const adjustAfterQuantity = computed(() => {
  const current = Number(adjustTarget.value?.quantity) || 0
  return current + adjustDelta.value
})

const adjustInvalid = computed(() => {
  const qty = Number(adjustQuantity.value) || 0
  return qty < 1 || qty > 1_000_000 || adjustAfterQuantity.value < 0
})

async function loadInventory(showLoading = true) {
  if (showLoading) loading.value = true
  errorMessage.value = ''
  try {
    inventoryItems.value = await inventoryApi.list()
  } catch (error) {
    errorMessage.value = error.message || '库存记录加载失败'
  } finally {
    if (showLoading) loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    sku: '',
    productName: '',
    spec: '',
    color: '',
    size: '',
    warehouse: '',
    warehouseLocation: '',
    warehouseKeeper: '',
    quantity: 0,
    remark: '',
  })
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    sku: row.sku || '',
    productName: row.productName || '',
    spec: row.spec || '',
    color: row.color || '',
    size: row.size || '',
    warehouse: row.warehouse || '',
    warehouseLocation: row.warehouseLocation || '',
    warehouseKeeper: row.warehouseKeeper || '',
    quantity: Number(row.quantity) || 0,
    remark: row.remark || '',
  })
  dialogOpen.value = true
}

async function saveInventory() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  errorMessage.value = ''
  const payload = {
    sku: form.sku.trim(),
    productName: form.productName.trim(),
    spec: form.spec.trim(),
    color: form.color.trim(),
    size: form.size.trim(),
    warehouse: form.warehouse.trim(),
    warehouseLocation: form.warehouseLocation.trim(),
    warehouseKeeper: form.warehouseKeeper.trim(),
    quantity: Number(form.quantity) || 0,
    remark: form.remark.trim(),
  }
  try {
    if (editingId.value) {
      await inventoryApi.update(editingId.value, payload)
      ElMessage.success('库存记录已更新')
    } else {
      await inventoryApi.create(payload)
      ElMessage.success('库存记录已新增')
    }
    dialogOpen.value = false
    await loadInventory(false)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function deleteInventory(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.productName}」（SKU：${row.sku}，仓库：${row.warehouse}）的库存记录吗？`,
      '删除库存',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await inventoryApi.delete(row.id)
    ElMessage.success('库存记录已删除')
    await loadInventory(false)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message || '删除失败')
  }
}

function openAdjust(row, mode) {
  adjustTarget.value = row
  adjustMode.value = mode
  adjustQuantity.value = 1
  adjustRemark.value = ''
  adjustDialogOpen.value = true
}

async function openLogs(row) {
  logTarget.value = row
  logItems.value = []
  logError.value = ''
  logDrawerOpen.value = true
  logLoading.value = true
  try {
    logItems.value = await inventoryApi.logs({ inventoryId: row.id })
  } catch (error) {
    logError.value = error.message || '出入库流水加载失败'
  } finally {
    logLoading.value = false
  }
}

async function submitAdjust() {
  if (!adjustTarget.value) return
  if (adjustInvalid.value) {
    ElMessage.warning(adjustAfterQuantity.value < 0
      ? `库存不足，当前库存为 ${adjustTarget.value.quantity}`
      : '请输入有效的调整数量')
    return
  }
  adjustSaving.value = true
  try {
    const updated = await inventoryApi.adjust(
      adjustTarget.value.id,
      adjustDelta.value,
      adjustRemark.value.trim(),
    )
    const index = inventoryItems.value.findIndex((item) => item.id === updated.id)
    if (index >= 0) inventoryItems.value[index] = updated
    ElMessage.success(adjustMode.value === 'increase'
      ? `库存已增加，当前库存 ${updated.quantity}`
      : `库存已扣减，当前库存 ${updated.quantity}`)
    adjustDialogOpen.value = false
  } catch (error) {
    ElMessage.error(error.message || '库存调整失败')
  } finally {
    adjustSaving.value = false
  }
}

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

function quantityTagType(quantity) {
  const value = Number(quantity) || 0
  if (value <= 0) return 'danger'
  if (value < 10) return 'warning'
  return 'success'
}

onMounted(() => loadInventory())
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">INVENTORY MANAGEMENT</p>
        <h1>库存管理</h1>
        <p class="page-description">
          管理存储货物库存：SKU、商品名、规格、颜色、大小与仓库信息，支持库存增加与扣减。
        </p>
      </div>
      <el-button type="primary" @click="openCreate">新增库存</el-button>
    </header>

    <el-alert
      v-if="errorMessage"
      :title="errorMessage"
      type="error"
      show-icon
      :closable="false"
    />

    <el-card class="surface-card" shadow="never">
      <div class="toolbar">
        <div class="toolbar-summary">
          <strong>{{ filteredItems.length }} 条库存记录</strong>
          <small>总库存数量 {{ totalQuantity }} · 仓库 {{ warehouseOptions.length }} 个</small>
        </div>
        <div class="toolbar-filters">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索 SKU / 商品名 / 规格 / 颜色 / 大小 / 仓库"
            class="search-input"
          />
          <el-select v-model="selectedWarehouse" clearable placeholder="全部仓库" class="warehouse-select">
            <el-option v-for="name in warehouseOptions" :key="name" :label="name" :value="name" />
          </el-select>
          <el-button :loading="loading" @click="loadInventory()">刷新</el-button>
        </div>
      </div>

      <el-table v-loading="loading" height="100%" :data="filteredItems" row-key="id">
        <el-table-column prop="sku" label="SKU" min-width="130" show-overflow-tooltip />
        <el-table-column prop="productName" label="商品名" min-width="160" show-overflow-tooltip />
        <el-table-column prop="spec" label="规格" min-width="100" show-overflow-tooltip>
          <template #default="{ row }">{{ row.spec || '—' }}</template>
        </el-table-column>
        <el-table-column prop="color" label="颜色" min-width="80" show-overflow-tooltip>
          <template #default="{ row }">{{ row.color || '—' }}</template>
        </el-table-column>
        <el-table-column prop="size" label="大小" min-width="80" show-overflow-tooltip>
          <template #default="{ row }">{{ row.size || '—' }}</template>
        </el-table-column>
        <el-table-column label="仓库信息" min-width="190">
          <template #default="{ row }">
            <div class="cell-main">{{ row.warehouse }}</div>
            <div class="cell-sub">
              {{ row.warehouseLocation || '未设置库位' }}
              <template v-if="row.warehouseKeeper"> · {{ row.warehouseKeeper }}</template>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="库存数量" width="110" align="right">
          <template #default="{ row }">
            <el-tag :type="quantityTagType(row.quantity)" effect="light">{{ row.quantity ?? 0 }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="openAdjust(row, 'increase')">增加</el-button>
            <el-button link type="warning" @click="openAdjust(row, 'decrease')">扣减</el-button>
            <el-button link type="info" @click="openLogs(row)">流水</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="deleteInventory(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无库存记录，请点击右上角新增库存" />
        </template>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑库存' : '新增库存'"
      width="min(720px, 94vw)"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="SKU" prop="sku">
            <el-input v-model="form.sku" maxlength="120" placeholder="例如：SKU-001" />
          </el-form-item>
          <el-form-item label="商品名" prop="productName">
            <el-input v-model="form.productName" maxlength="200" placeholder="货物 / 商品名称" />
          </el-form-item>
          <el-form-item label="规格">
            <el-input v-model="form.spec" maxlength="100" placeholder="例如：500ml / 标准版" />
          </el-form-item>
          <el-form-item label="颜色">
            <el-input v-model="form.color" maxlength="60" placeholder="例如：黑色" />
          </el-form-item>
          <el-form-item label="大小">
            <el-input v-model="form.size" maxlength="60" placeholder="例如：L / 均码" />
          </el-form-item>
          <el-form-item label="仓库名称" prop="warehouse">
            <el-input v-model="form.warehouse" maxlength="120" placeholder="例如：上海一号仓" />
          </el-form-item>
          <el-form-item label="库位">
            <el-input v-model="form.warehouseLocation" maxlength="120" placeholder="例如：A区-03-02" />
          </el-form-item>
          <el-form-item label="仓管员">
            <el-input v-model="form.warehouseKeeper" maxlength="100" placeholder="仓库负责人" />
          </el-form-item>
          <el-form-item label="库存数量" prop="quantity">
            <el-input-number
              v-model="form.quantity"
              :min="0"
              :max="100000000"
              :step="1"
              :precision="0"
              controls-position="right"
              class="full-width"
            />
            <span class="field-hint">新增时作为初始库存；保存后也可通过列表中的“增加 / 扣减”操作调整库存。</span>
          </el-form-item>
          <el-form-item label="备注" class="form-wide">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveInventory">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="adjustDialogOpen"
      :title="adjustMode === 'increase' ? '增加库存' : '扣减库存'"
      width="min(480px, 94vw)"
      destroy-on-close
    >
      <div v-if="adjustTarget" class="adjust-panel">
        <div class="adjust-summary">
          <strong>{{ adjustTarget.productName }}</strong>
          <span>SKU：{{ adjustTarget.sku }} · 仓库：{{ adjustTarget.warehouse }}</span>
          <span>当前库存：{{ adjustTarget.quantity ?? 0 }}</span>
        </div>
        <el-radio-group v-model="adjustMode">
          <el-radio-button value="increase">增加库存</el-radio-button>
          <el-radio-button value="decrease">扣减库存</el-radio-button>
        </el-radio-group>
        <div class="adjust-input-row">
          <span>调整数量</span>
          <el-input-number
            v-model="adjustQuantity"
            :min="1"
            :max="1000000"
            :step="1"
            :precision="0"
            controls-position="right"
          />
        </div>
        <div class="adjust-preview" :class="{ 'is-error': adjustInvalid }">
          <template v-if="adjustAfterQuantity < 0">库存不足，当前库存为 {{ adjustTarget.quantity ?? 0 }}</template>
          <template v-else>
            调整后库存：<strong>{{ adjustAfterQuantity }}</strong>
            （{{ adjustDelta > 0 ? `+${adjustDelta}` : adjustDelta }}）
          </template>
        </div>
        <el-input
          v-model="adjustRemark"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="备注（选填），例如：采购入库、盘点修正、订单出库等"
        />
      </div>
      <template #footer>
        <el-button @click="adjustDialogOpen = false">取消</el-button>
        <el-button
          type="primary"
          :loading="adjustSaving"
          :disabled="adjustInvalid"
          @click="submitAdjust"
        >{{ adjustMode === 'increase' ? '确认增加' : '确认扣减' }}</el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="logDrawerOpen"
      :title="logTarget ? `出入库流水 · ${logTarget.productName}` : '出入库流水'"
      size="min(760px, 96vw)"
      destroy-on-close
    >
      <el-alert
        v-if="logError"
        :title="logError"
        type="error"
        show-icon
        :closable="false"
        class="log-alert"
      />
      <div v-if="logTarget" class="log-summary">
        <span>SKU：{{ logTarget.sku }}</span>
        <span>仓库：{{ logTarget.warehouse }}</span>
        <span>当前库存：{{ logTarget.quantity ?? 0 }}</span>
      </div>
      <el-table v-loading="logLoading" :data="logItems" row-key="id" max-height="60vh">
        <el-table-column label="类型" width="86">
          <template #default="{ row }">
            <el-tag :type="row.changeType === 'INCREASE' ? 'success' : 'warning'" effect="light">
              {{ row.changeType === 'INCREASE' ? '入库' : '出库' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变动数量" width="96" align="right">
          <template #default="{ row }">
            {{ row.changeType === 'INCREASE' ? '+' : '-' }}{{ row.quantity }}
          </template>
        </el-table-column>
        <el-table-column label="变动前 → 变动后" width="130" align="center">
          <template #default="{ row }">{{ row.beforeQuantity }} → {{ row.afterQuantity }}</template>
        </el-table-column>
        <el-table-column prop="operator" label="操作人" min-width="100" show-overflow-tooltip />
        <el-table-column label="备注" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无出入库流水记录" />
        </template>
      </el-table>
    </el-drawer>
  </section>
</template>

<style scoped>
.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.page-heading h1 {
  margin: 0;
  color: #17243b;
  font-size: 26px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #4b5fc0;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.page-description {
  margin: 8px 0 0;
  color: #5c6675;
  font-size: 13px;
}

.surface-card {
  border: 1px solid #e8edf5;
  border-radius: 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.toolbar-summary {
  display: grid;
  gap: 4px;
}

.toolbar-summary strong {
  color: #34445e;
  font-size: 14px;
}

.toolbar-summary small {
  color: #8b97aa;
  font-size: 12px;
}

.toolbar-filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.search-input {
  width: 260px;
}

.warehouse-select {
  width: 150px;
}

.cell-main {
  color: #1e293b;
  font-weight: 600;
}

.cell-sub {
  margin-top: 2px;
  color: #8b97aa;
  font-size: 11px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

.form-wide {
  grid-column: 1 / -1;
}

.full-width {
  width: 100%;
}

.field-hint {
  display: block;
  margin-top: 4px;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
}

.adjust-panel {
  display: grid;
  gap: 14px;
}

.adjust-summary {
  display: grid;
  gap: 4px;
  padding: 12px 14px;
  border: 1px solid #e2ebf7;
  border-radius: 12px;
  background: #f8fbff;
}

.adjust-summary strong {
  color: #17243b;
  font-size: 14px;
}

.adjust-summary span {
  color: #64748b;
  font-size: 12px;
}

.adjust-input-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #475569;
  font-size: 13px;
}

.adjust-preview {
  padding: 9px 12px;
  border-radius: 10px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 13px;
}

.adjust-preview.is-error {
  background: #fef2f2;
  color: #b91c1c;
}

.log-alert {
  margin-bottom: 12px;
}

.log-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  margin-bottom: 12px;
  padding: 10px 14px;
  border: 1px solid #e2ebf7;
  border-radius: 10px;
  background: #f8fbff;
  color: #64748b;
  font-size: 12px;
}

@media (max-width: 800px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }

  .form-wide {
    grid-column: auto;
  }

  .search-input {
    width: 100%;
  }
}
</style>
