<script setup>
import { useAuthStore } from "../stores/auth"
const auth = useAuthStore()
import { computed, onMounted, reactive, ref, watch } from 'vue'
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
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTag,
} from 'element-plus'
import { useRouter } from 'vue-router'
import { propertyApi } from '../api'

const router = useRouter()
const assetTree = ref([])
const staffOptions = ref([])
const loading = ref(false)
const saving = ref(false)
const uploadingIcon = ref(false)
const dialogOpen = ref(false)
const editingId = ref(null)
const purchaseMode = ref(false)
const errorMessage = ref('')
const formRef = ref()
const keyword = ref('')
const statusFilter = ref('')
const assetTab = ref('parents')
const activeParentTab = ref('')
const form = reactive({
  parentId: null,
  name: '',
  category: '',
  icon: '📦',
  estimatedValue: 0,
  purchasePrice: null,
  purchaseDate: '',
  managerStaffId: null,
  ownerStaffId: null,
  remark: '',
})

const flatAssets = computed(() => {
  const rows = []
  function visit(nodes, depth = 0) {
    for (const node of nodes) {
      rows.push({ ...node, depth })
      visit(node.children || [], depth + 1)
    }
  }
  visit(assetTree.value)
  return rows
})
const topAssets = computed(() => assetTree.value || [])

function toTableRow(asset, depth) {
  const { children, ...rest } = asset
  return { ...rest, depth }
}

const parentSubTabs = computed(() => topAssets.value
  .map((parent) => {
    const descendants = []
    function collect(nodes, depth) {
      for (const node of nodes) {
        descendants.push(toTableRow(node, depth))
        collect(node.children || [], depth + 1)
      }
    }
    collect(parent.children || [], 0)
    return {
      id: parent.id,
      name: parent.name || '未命名资产',
      icon: parent.icon,
      count: descendants.length,
      descendants,
    }
  })
  .filter((tab) => tab.count > 0))
const currentParentTab = computed(() => parentSubTabs.value.find(
  (tab) => String(tab.id) === String(activeParentTab.value),
) || parentSubTabs.value[0] || null)

function matchesAssetFilters(asset) {
  const kw = keyword.value.trim().toLowerCase()
  const matchesKeyword = !kw
    || asset.name?.toLowerCase().includes(kw)
    || asset.category?.toLowerCase().includes(kw)
  const matchesStatus = !statusFilter.value || asset.status === statusFilter.value
  return matchesKeyword && matchesStatus
}

const tableAssets = computed(() => {
  if (assetTab.value === 'parents') {
    return topAssets.value
      .map((asset) => toTableRow(asset, 0))
      .filter(matchesAssetFilters)
  }
  return (currentParentTab.value?.descendants || []).filter(matchesAssetFilters)
})

watch(parentSubTabs, (tabs) => {
  if (!tabs.length) {
    activeParentTab.value = ''
    return
  }
  const exists = tabs.some((tab) => String(tab.id) === String(activeParentTab.value))
  if (!exists) {
    activeParentTab.value = String(tabs[0].id)
  }
}, { immediate: true })

const activeCount = computed(() => flatAssets.value.filter((asset) => asset.status === 'ACTIVE').length)
const childCount = computed(() => flatAssets.value.filter((asset) => asset.parentId != null).length)
const parentOptions = computed(() => {
  const excludedIds = new Set()
  function collect(node) {
    excludedIds.add(node.id)
    for (const child of node.children || []) collect(child)
  }
  if (editingId.value) {
    const current = flatAssets.value.find((asset) => asset.id === editingId.value)
    if (current) {
      const source = findAssetNode(assetTree.value, editingId.value)
      if (source) collect(source)
    }
  }
  return flatAssets.value.filter((asset) => asset.status === 'ACTIVE' && !excludedIds.has(asset.id))
})
const editingHasChildren = computed(() => {
  if (!editingId.value) return false
  const source = findAssetNode(assetTree.value, editingId.value)
  return !!(source && source.children && source.children.length)
})
const formRules = {
  name: [{ required: true, whitespace: true, message: '请输入资产名称', trigger: 'blur' }],
}

function findAssetNode(nodes, id) {
  for (const node of nodes) {
    if (node.id === id) return node
    const found = findAssetNode(node.children || [], id)
    if (found) return found
  }
  return null
}

function staffLabel(id) {
  if (id == null) return '—'
  const staff = staffOptions.value.find((item) => item.id === id)
  return staff ? `${staff.name || '未命名'}${staff.department ? ` · ${staff.department}` : ''}` : '—'
}

function isImageIcon(icon) {
  if (typeof icon !== 'string') return false
  const text = icon.trim()
  return text.startsWith('/public/property-icons/') || /^https?:\/\//i.test(text)
}

function iconUrl(icon) {
  if (!isImageIcon(icon)) return ''
  const text = String(icon).trim()
  if (/^https?:\/\//i.test(text)) return text
  const baseUrl = import.meta.env.VITE_API_BASE_URL || window.location.origin
  return `${new URL(baseUrl, window.location.origin).origin}${text}`
}

function formatMoney(value) {
  const amount = Number(value || 0)
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
    minimumFractionDigits: 2,
  }).format(amount)
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

function statusText(status) {
  return ({ ACTIVE: '在用', CONSUMED: '已消耗', ARCHIVED: '已归档' })[status] || status || '—'
}

function statusType(status) {
  return status === 'ACTIVE' ? 'success' : status === 'CONSUMED' ? 'warning' : 'info'
}

async function loadPage() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [tree, staff] = await Promise.all([
      propertyApi.assets(),
      propertyApi.staffOptions(),
    ])
    assetTree.value = tree || []
    staffOptions.value = staff || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    parentId: null,
    name: '',
    category: '',
    icon: '📦',
    estimatedValue: 0,
    purchasePrice: null,
    purchaseDate: '',
    managerStaffId: null,
    ownerStaffId: null,
    remark: '',
  })
}

function openCreate(isPurchase = false) {
  editingId.value = null
  purchaseMode.value = isPurchase
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(asset) {
  editingId.value = asset.id
  purchaseMode.value = false
  Object.assign(form, {
    parentId: asset.parentId ?? null,
    name: asset.name || '',
    category: asset.category || '',
    icon: asset.icon || '📦',
    estimatedValue: Number(asset.estimatedValue || 0),
    purchasePrice: asset.purchasePrice == null ? null : Number(asset.purchasePrice),
    purchaseDate: asset.purchaseDate ? String(asset.purchaseDate).slice(0, 19) : '',
    managerStaffId: asset.managerStaffId ?? null,
    ownerStaffId: asset.ownerStaffId ?? null,
    remark: asset.remark || '',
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

async function saveAsset() {
  if (!formRef.value) return
  if (!editingId.value && purchaseMode.value && Number(form.purchasePrice || 0) < 0.01) {
    errorMessage.value = '购入资产时请填写大于 0 的购入金额'
    ElMessage.error(errorMessage.value)
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      parentId: form.parentId || null,
      name: form.name.trim(),
      category: form.category.trim() || null,
      icon: form.icon.trim() || null,
      estimatedValue: Number(form.estimatedValue || 0),
      purchasePrice: editingId.value || !purchaseMode.value || form.purchasePrice == null
        ? null
        : Number(form.purchasePrice),
      purchaseDate: editingId.value || !purchaseMode.value || !form.purchaseDate
        ? null
        : form.purchaseDate,
      managerStaffId: form.managerStaffId || null,
      ownerStaffId: form.ownerStaffId || null,
      remark: form.remark.trim() || null,
    }
    if (editingId.value) {
      await propertyApi.updateAsset(editingId.value, payload)
      ElMessage.success('资产信息已更新')
    } else {
      await propertyApi.createAsset(payload)
      ElMessage.success(purchaseMode.value ? '资产购入记录已登记' : '资产已登记')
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

async function changeAssetStatus(asset, action) {
  const isConsume = action === 'consume'
  try {
    await ElMessageBox.confirm(
      isConsume
        ? `确认将“${asset.name}”标记为已消耗？该操作会保留资产及历史记录。`
        : `确认归档“${asset.name}”？归档后不会再出现在在用资产中。`,
      isConsume ? '消耗资产' : '归档资产',
      { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }

  errorMessage.value = ''
  try {
    const payload = { remark: isConsume ? '后台标记为已消耗' : '后台归档' }
    if (isConsume) await propertyApi.consumeAsset(asset.id, payload)
    else await propertyApi.archiveAsset(asset.id, payload)
    ElMessage.success(isConsume ? '资产已标记为消耗' : '资产已归档')
    await loadPage()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  }
}

function goToLogs(asset) {
  router.push({ name: 'property-logs', query: { type: 'asset', assetId: String(asset.id) } })
}

onMounted(loadPage)
</script>

<template>
  <section class="page-section property-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · ASSETS</span>
        <h1>资产管理</h1>
        <p>登记资产、维护子资产层级，并追踪购入、消耗和归档记录。</p>
      </div>
      <div class="heading-actions">
        <el-button plain @click="openCreate(false)">新增资产</el-button>
        <el-button type="primary" @click="openCreate(true)">购入资产</el-button>
      </div>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>资产条目</span><strong>{{ flatAssets.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>在用资产</span><strong>{{ activeCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>子资产</span><strong>{{ childCount }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel property-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>资产清单</h2>
          <p>归档与消耗不会删除记录；父级资产需先处理启用中的子资产。</p>
        </div>
        <div class="inline-search">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索名称或分类"
            @keyup.enter="loadPage"
          />
          <el-select v-model="statusFilter" clearable placeholder="全部状态" class="status-select">
            <el-option label="在用" value="ACTIVE" />
            <el-option label="已消耗" value="CONSUMED" />
            <el-option label="已归档" value="ARCHIVED" />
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

      <el-tabs v-model="assetTab" class="asset-mode-tabs">
        <el-tab-pane label="资产管理" name="parents" />
        <el-tab-pane label="子资产管理" name="children" />
      </el-tabs>

      <template v-if="assetTab === 'children'">
        <el-tabs v-if="parentSubTabs.length" v-model="activeParentTab" class="asset-parent-tabs">
          <el-tab-pane
            v-for="parent in parentSubTabs"
            :key="parent.id"
            :label="`${parent.name}（${parent.count}）`"
            :name="String(parent.id)"
          />
        </el-tabs>
        <el-empty v-else description="暂无父资产下的子资产" :image-size="80" />
      </template>

      <div
        v-if="assetTab === 'parents' || parentSubTabs.length"
        class="property-table-wrap"
      >
        <el-table height="100%" :data="tableAssets" row-key="id" stripe v-loading="loading">
          <el-table-column label="资产" min-width="230">
            <template #default="{ row }">
              <div class="property-name" :style="{ paddingLeft: `${row.depth * 18}px` }">
                <span class="property-icon">
                  <img v-if="isImageIcon(row.icon)" :src="iconUrl(row.icon)" alt="" />
                  <span v-else>{{ row.icon || '📦' }}</span>
                </span>
                <span>{{ row.name }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="category" label="分类" min-width="110">
            <template #default="{ row }">{{ row.category || '—' }}</template>
          </el-table-column>
          <el-table-column label="预估价值" min-width="130">
            <template #default="{ row }">{{ formatMoney(row.estimatedValue) }}</template>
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
              <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="更新时间" min-width="165">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" min-width="220" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goToLogs(row)">流水</el-button>
              <el-button v-if="row.status === 'ACTIVE'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button
                v-if="row.status === 'ACTIVE'"
                link
                type="warning"
                @click="changeAssetStatus(row, 'consume')"
              >消耗</el-button>
              <el-button
                v-if="row.status === 'ACTIVE'"
                link
                type="danger"
                @click="changeAssetStatus(row, 'archive')"
              >归档</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty :description="assetTab === 'parents' ? '暂无父资产数据' : '该父资产下暂无子资产'" />
          </template>
        </el-table>
      </div>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑资产' : purchaseMode ? '购入资产' : '新增资产'"
      width="760px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="property-form-grid">
          <el-form-item label="资产名称" prop="name">
            <el-input v-model="form.name" maxlength="128" />
          </el-form-item>
          <el-form-item label="资产分类">
            <el-input v-model="form.category" maxlength="100" placeholder="例如：电子设备" />
          </el-form-item>
          <el-form-item label="父级资产">
            <el-select v-model="form.parentId" clearable filterable placeholder="无（顶级资产）">
              <el-option
                v-for="asset in parentOptions"
                :key="asset.id"
                :label="`${'　'.repeat(asset.depth)}${asset.name}`"
                :value="asset.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="图标">
            <div class="icon-editor">
              <el-input v-model="form.icon" maxlength="500" clearable placeholder="选择 Emoji、直接粘贴图片链接或上传图片" />
              <label class="icon-upload">
                <el-button plain :loading="uploadingIcon">上传图片</el-button>
                <input type="file" accept="image/png,image/jpeg,image/gif" @change="uploadIcon" />
              </label>
            </div>
            <p class="icon-editor-hint">
              支持直接粘贴 http(s) 图片链接；也可从下方选择 Emoji 或点击「上传图片」。
            </p>
            <div v-if="isImageIcon(form.icon)" class="icon-preview">
              <img :src="iconUrl(form.icon)" alt="图标预览" />
              <span>图片预览</span>
            </div>
            <div class="emoji-options">
              <button
                v-for="emoji in ['📦', '💻', '🚗', '🏠', '🪑', '🛠️']"
                :key="emoji"
                type="button"
                :class="{ selected: form.icon === emoji }"
                @click="form.icon = emoji"
              >{{ emoji }}</button>
            </div>
          </el-form-item>
          <el-form-item label="预估价值">
            <el-input-number
              v-model="form.estimatedValue"
              :min="0"
              :precision="2"
              :step="100"
              controls-position="right"
              :disabled="editingHasChildren"
            />
            <p v-if="editingHasChildren" class="icon-editor-hint">
              已有子资产，预估价值由子资产金额自动汇总。
            </p>
          </el-form-item>
          <el-form-item v-if="purchaseMode && !editingId" label="购入金额">
            <el-input-number v-model="form.purchasePrice" :min="0" :precision="2" :step="100" controls-position="right" />
          </el-form-item>
          <el-form-item v-if="purchaseMode && !editingId" label="购入时间">
            <el-date-picker
              v-model="form.purchaseDate"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="选择购入时间"
            />
          </el-form-item>
          <el-form-item v-if="editingId" label="购入金额">
            <span class="readonly-value">{{ form.purchasePrice == null ? '—' : formatMoney(form.purchasePrice) }}</span>
          </el-form-item>
          <el-form-item v-if="editingId" label="购入时间">
            <span class="readonly-value">{{ formatDateTime(form.purchaseDate) }}</span>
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
        <el-button type="primary" :loading="saving" @click="saveAsset">保存</el-button>
      </template>
    </el-dialog>

  </section>
</template>

<style scoped>
.property-page { min-width: 0; }
.heading-actions { display: flex; gap: 10px; }
.property-table-card { min-width: 0; }
.asset-mode-tabs { flex: 0 0 auto; }
.asset-mode-tabs :deep(.el-tabs__header) { margin-bottom: 12px; }
.asset-parent-tabs { flex: 0 0 auto; }
.asset-parent-tabs :deep(.el-tabs__header) { margin-bottom: 10px; }
.asset-parent-tabs :deep(.el-tabs__item) { height: 34px; line-height: 34px; font-size: 13px; }
.property-table-wrap { width: 100%; overflow-x: auto; }
.property-name { display: flex; align-items: center; gap: 10px; min-height: 34px; }
.property-icon { display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; flex: 0 0 32px; border-radius: 9px; background: #f0f4f8; font-size: 19px; overflow: hidden; }
.property-icon img { width: 100%; height: 100%; object-fit: cover; }
.staff-cell { display: grid; gap: 3px; }
.staff-cell small, .property-table-card small { color: #8a94a6; }
.property-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 20px; }
.property-form-grid :deep(.el-select), .property-form-grid :deep(.el-input-number), .property-form-grid :deep(.el-date-editor) { width: 100%; }
.property-form-span { grid-column: 1 / -1; }
.icon-editor { display: flex; align-items: center; gap: 8px; width: 100%; }
.icon-editor :deep(.el-input) { flex: 1; }
.icon-upload { position: relative; }
.icon-upload input { position: absolute; inset: 0; width: 100%; opacity: 0; cursor: pointer; }
.icon-editor-hint { width: 100%; margin: 6px 0 0; color: #8a94a6; font-size: 12px; line-height: 1.5; }
.icon-preview { display: flex; align-items: center; gap: 8px; width: 100%; margin-top: 8px; color: #64748b; font-size: 12px; }
.icon-preview img { width: 36px; height: 36px; border: 1px solid #e2e8f0; border-radius: 9px; background: #f8fafc; object-fit: cover; }
.emoji-options { display: flex; gap: 6px; margin-top: 8px; }
.emoji-options button { width: 32px; height: 30px; border: 1px solid #dfe5ec; border-radius: 7px; background: white; cursor: pointer; font-size: 17px; }
.emoji-options button.selected { border-color: #409eff; background: #ecf5ff; }
.readonly-value { color: #606266; line-height: 32px; }
.property-alert { margin-bottom: 16px; }
.property-pagination { justify-content: flex-end; margin-top: 18px; }
.status-select { width: 130px; }

@media (max-width: 760px) {
  .heading-actions { flex-wrap: wrap; }
  .property-form-grid { grid-template-columns: 1fr; }
  .property-form-span { grid-column: auto; }
  .property-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
  .property-page :deep(.inline-search) { flex-wrap: wrap; }
}
</style>
