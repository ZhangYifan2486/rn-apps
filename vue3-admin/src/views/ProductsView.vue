<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { inventoryApi, productApi } from '../api'

const products = ref([])
const inventories = ref([])
const loading = ref(false)
const saving = ref(false)
const uploadingImage = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const dialogOpen = ref(false)
const editingId = ref(null)
const formRef = ref()

const form = reactive({
  sku: '',
  name: '',
  mainImage: '',
  frontUrl: '',
  backUrl: '',
  inventoryId: null,
  remark: '',
})

const rules = {
  sku: [{ required: true, whitespace: true, message: '请输入商品 SKU', trigger: 'blur' }],
  name: [{ required: true, whitespace: true, message: '请输入商品名', trigger: 'blur' }],
}

const filteredProducts = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return products.value
  return products.value.filter((item) => [
    item.sku,
    item.name,
    item.remark,
    item.frontUrl,
    item.backUrl,
    item.inventorySku,
    item.inventoryWarehouse,
  ].some((value) => String(value || '').toLowerCase().includes(kw)))
})

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true
  errorMessage.value = ''
  try {
    const [productRows, inventoryRows] = await Promise.all([
      productApi.list(),
      inventoryApi.list(),
    ])
    products.value = productRows || []
    inventories.value = inventoryRows || []
  } catch (error) {
    errorMessage.value = error.message || '商品数据加载失败'
  } finally {
    if (showLoading) loading.value = false
  }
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

function inventoryLabel(inventory) {
  const parts = [inventory.sku, inventory.productName, inventory.warehouse]
  if (inventory.warehouseLocation) parts.push(inventory.warehouseLocation)
  return `${parts.filter(Boolean).join(' · ')}（库存 ${inventory.quantity ?? 0}）`
}

function variantText(row) {
  return [row.inventorySpec, row.inventoryColor, row.inventorySize]
    .filter(Boolean)
    .join(' / ')
}

function resetForm() {
  Object.assign(form, {
    sku: '',
    name: '',
    mainImage: '',
    frontUrl: '',
    backUrl: '',
    inventoryId: null,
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
    name: row.name || '',
    mainImage: row.mainImage || '',
    frontUrl: row.frontUrl || '',
    backUrl: row.backUrl || '',
    inventoryId: row.inventoryId ?? null,
    remark: row.remark || '',
  })
  dialogOpen.value = true
}

async function uploadMainImage(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 5_000_000) {
    ElMessage.warning('商品主图不能超过 5 MB')
    return
  }
  const data = new FormData()
  data.append('file', file)
  uploadingImage.value = true
  try {
    form.mainImage = await productApi.uploadImage(data)
    ElMessage.success('主图上传成功')
  } catch (error) {
    ElMessage.error(error.message || '主图上传失败')
  } finally {
    uploadingImage.value = false
  }
}

async function saveProduct() {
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
    name: form.name.trim(),
    mainImage: form.mainImage.trim(),
    frontUrl: form.frontUrl.trim(),
    backUrl: form.backUrl.trim(),
    inventoryId: form.inventoryId || null,
    remark: form.remark.trim(),
  }
  try {
    if (editingId.value) {
      await productApi.update(editingId.value, payload)
      ElMessage.success('商品已更新')
    } else {
      await productApi.create(payload)
      ElMessage.success('商品已创建')
    }
    dialogOpen.value = false
    await loadAll(false)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function deleteProduct(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除商品「${row.name}」（SKU：${row.sku}）吗？`,
      '删除商品',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await productApi.delete(row.id)
    ElMessage.success('商品已删除')
    await loadAll(false)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message || '删除失败')
  }
}

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

function stockTagType(quantity) {
  return (Number(quantity) || 0) <= 0 ? 'danger' : 'success'
}

onMounted(() => loadAll())
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PRODUCT MANAGEMENT</p>
        <h1>商品管理</h1>
        <p class="page-description">
          管理商品 SKU、主图、商品名、前台链接、后台链接以及绑定的库存记录，支持新增、编辑、删除与查询。
        </p>
      </div>
      <el-button type="primary" @click="openCreate">新增商品</el-button>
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
          <strong>{{ filteredProducts.length }} 个商品</strong>
          <small>已绑定库存 {{ products.filter((item) => item.inventoryId).length }} 个</small>
        </div>
        <div class="toolbar-filters">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索 SKU / 商品名 / 库存 SKU / 仓库"
            class="search-input"
          />
          <el-button :loading="loading" @click="loadAll()">刷新</el-button>
        </div>
      </div>

      <el-table v-loading="loading" height="100%" :data="filteredProducts" row-key="id">
        <el-table-column label="主图" width="88" align="center">
          <template #default="{ row }">
            <div class="image-cell">
              <img v-if="row.mainImage" :src="resolveImageUrl(row.mainImage)" :alt="row.name" />
              <span v-else>无图</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="sku" label="SKU" min-width="130" show-overflow-tooltip />
        <el-table-column label="商品名" min-width="170">
          <template #default="{ row }">
            <div class="cell-main">{{ row.name }}</div>
            <div v-if="row.remark" class="cell-sub" :title="row.remark">{{ row.remark }}</div>
          </template>
        </el-table-column>
        <el-table-column label="前台链接" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <a
              v-if="row.frontUrl"
              class="link-cell"
              :href="row.frontUrl"
              target="_blank"
              rel="noopener noreferrer"
              :title="row.frontUrl"
            >{{ row.frontUrl }}</a>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="后台链接" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <a
              v-if="row.backUrl"
              class="link-cell"
              :href="row.backUrl"
              target="_blank"
              rel="noopener noreferrer"
              :title="row.backUrl"
            >{{ row.backUrl }}</a>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="绑定库存" min-width="230">
          <template #default="{ row }">
            <template v-if="row.inventoryId">
              <div class="cell-main inventory-line">
                <span>{{ row.inventorySku || `库存 #${row.inventoryId}` }}</span>
                <el-tag size="small" :type="stockTagType(row.inventoryQuantity)" effect="light">
                  库存 {{ row.inventoryQuantity ?? 0 }}
                </el-tag>
              </div>
              <div class="cell-sub">
                {{ row.inventoryProductName || '—' }} · {{ row.inventoryWarehouse || '—' }}
                <template v-if="row.inventoryWarehouseLocation"> / {{ row.inventoryWarehouseLocation }}</template>
              </div>
              <div v-if="variantText(row)" class="cell-sub">{{ variantText(row) }}</div>
            </template>
            <span v-else class="muted">未绑定库存</span>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="deleteProduct(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无商品，请点击右上角新增商品" />
        </template>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑商品' : '新增商品'"
      width="min(760px, 94vw)"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="SKU" prop="sku">
            <el-input v-model="form.sku" maxlength="120" placeholder="例如：SKU-001" />
          </el-form-item>
          <el-form-item label="商品名" prop="name">
            <el-input v-model="form.name" maxlength="200" placeholder="商品名称" />
          </el-form-item>
          <el-form-item label="主图" class="form-wide">
            <div class="image-editor">
              <div class="image-preview">
                <img v-if="form.mainImage" :src="resolveImageUrl(form.mainImage)" alt="商品主图预览" />
                <span v-else>暂无主图</span>
              </div>
              <div class="image-editor-body">
                <div class="image-input-row">
                  <el-input
                    v-model="form.mainImage"
                    maxlength="500"
                    clearable
                    placeholder="粘贴外部图片链接，或上传本地图片"
                  />
                  <label class="image-upload">
                    <el-button plain :loading="uploadingImage">上传图片</el-button>
                    <input type="file" accept="image/png,image/jpeg,image/gif" @change="uploadMainImage" />
                  </label>
                  <el-button v-if="form.mainImage" link type="danger" @click="form.mainImage = ''">清除</el-button>
                </div>
                <p class="image-tip">支持 PNG、JPG、GIF，上传大小不超过 5 MB，保存至后端 public/product-images。</p>
              </div>
            </div>
          </el-form-item>
          <el-form-item label="前台链接">
            <el-input v-model="form.frontUrl" maxlength="500" clearable placeholder="例如：https://shop.example.com/item/1" />
          </el-form-item>
          <el-form-item label="后台链接">
            <el-input v-model="form.backUrl" maxlength="500" clearable placeholder="例如：https://admin.example.com/item/1" />
          </el-form-item>
          <el-form-item label="绑定库存" class="form-wide">
            <el-select
              v-model="form.inventoryId"
              clearable
              filterable
              placeholder="不绑定或选择一条库存记录"
              class="full-width"
            >
              <el-option
                v-for="inventory in inventories"
                :key="inventory.id"
                :label="inventoryLabel(inventory)"
                :value="inventory.id"
              />
            </el-select>
            <span class="field-hint">绑定后，商品列表会展示该库存的 SKU、仓库信息与实时库存数量。</span>
          </el-form-item>
          <el-form-item label="备注" class="form-wide">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveProduct">保存</el-button>
      </template>
    </el-dialog>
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
  width: 280px;
}

.image-cell {
  width: 56px;
  height: 56px;
  margin: 0 auto;
  display: grid;
  place-items: center;
  overflow: hidden;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #f8fafc;
  color: #94a3b8;
  font-size: 11px;
}

.image-cell img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cell-main {
  color: #1e293b;
  font-weight: 600;
}

.cell-sub {
  margin-top: 2px;
  overflow: hidden;
  color: #8b97aa;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.inventory-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.link-cell {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  color: #2563eb;
  font-size: 12px;
  text-decoration: none;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: bottom;
}

.link-cell:hover {
  text-decoration: underline;
}

.muted {
  color: #94a3b8;
  font-size: 12px;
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

.image-editor {
  display: flex;
  gap: 14px;
  width: 100%;
}

.image-preview {
  width: 112px;
  height: 112px;
  flex: none;
  display: grid;
  place-items: center;
  overflow: hidden;
  border: 1px dashed #cbd5e1;
  border-radius: 12px;
  background: #f8fafc;
  color: #94a3b8;
  font-size: 12px;
}

.image-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.image-editor-body {
  flex: 1;
  min-width: 0;
  display: grid;
  align-content: start;
  gap: 6px;
}

.image-input-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.image-input-row .el-input {
  flex: 1;
  min-width: 180px;
}

.image-upload {
  display: inline-flex;
}

.image-upload input {
  display: none;
}

.image-tip {
  margin: 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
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

  .image-editor {
    flex-direction: column;
  }
}
</style>
