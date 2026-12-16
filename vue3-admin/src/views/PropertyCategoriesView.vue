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

const categories = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const editingId = ref(null)
const errorMessage = ref('')
const formRef = ref()
const statusFilter = ref('')
const form = reactive({
  name: '',
  description: '',
  sortOrder: 0,
  status: 'ACTIVE',
})

const visibleCategories = computed(() => categories.value.filter((category) =>
  !statusFilter.value || category.status === statusFilter.value))
const activeCount = computed(() => categories.value.filter((category) => category.status === 'ACTIVE').length)
const rules = {
  name: [
    { required: true, whitespace: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 100, message: '分类名称不能超过 100 个字符', trigger: 'blur' },
  ],
}

async function loadCategories() {
  loading.value = true
  errorMessage.value = ''
  try {
    categories.value = await propertyApi.categories() || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, { name: '', description: '', sortOrder: 0, status: 'ACTIVE' })
}

function openCreate() {
  editingId.value = null
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(category) {
  editingId.value = category.id
  Object.assign(form, {
    name: category.name || '',
    description: category.description || '',
    sortOrder: category.sortOrder || 0,
    status: category.status || 'ACTIVE',
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function saveCategory() {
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
      name: form.name.trim(),
      description: form.description.trim() || null,
      sortOrder: Number(form.sortOrder) || 0,
      status: form.status,
    }
    if (editingId.value) {
      await propertyApi.updateCategory(editingId.value, payload)
      ElMessage.success('分类已更新')
    } else {
      await propertyApi.createCategory(payload)
      ElMessage.success('分类已创建')
    }
    dialogOpen.value = false
    await loadCategories()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function deactivateCategory(category) {
  try {
    await ElMessageBox.confirm(
      `确定停用“${category.name}”吗？历史流水将保留该分类名称。`,
      '停用资金分类',
      { confirmButtonText: '停用', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }

  errorMessage.value = ''
  try {
    await propertyApi.deactivateCategory(category.id)
    ElMessage.success('分类已停用')
    await loadCategories()
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message)
  }
}

onMounted(loadCategories)
</script>

<template>
  <section class="page-section property-category-page">
    <div class="page-heading">
      <div>
        <span class="eyebrow">PROPERTY · CATEGORIES</span>
        <h1>资金分类管理</h1>
        <p>维护资金增加、扣减时可选择的分类；停用不会改写历史流水。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增分类</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>分类总数</span><strong>{{ categories.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>启用分类</span><strong>{{ activeCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>历史记录</span><strong>停用后仍可查询</strong></el-card>
    </div>

    <el-card shadow="never" class="panel category-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>分类列表</h2>
          <p>资金操作仅允许选择启用分类，已停用分类仍可用于筛选历史记录。</p>
        </div>
        <div class="category-toolbar">
          <el-select v-model="statusFilter" clearable placeholder="全部状态">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="INACTIVE" />
          </el-select>
          <el-button plain :loading="loading" @click="loadCategories">刷新</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="category-alert"
      />

      <div class="category-table-wrap">
        <el-table height="100%" :data="visibleCategories" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="name" label="分类名称" min-width="180" />
          <el-table-column prop="description" label="说明" min-width="240">
            <template #default="{ row }">{{ row.description || '—' }}</template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="100" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'">
                {{ row.status === 'ACTIVE' ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="更新时间" min-width="170">
            <template #default="{ row }">{{ row.updatedAt || row.createdAt || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button
                v-if="row.status === 'ACTIVE'"
                link
                type="danger"
                @click="deactivateCategory(row)"
              >停用</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无资金分类" /></template>
        </el-table>
      </div>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑资金分类' : '新增资金分类'"
      width="560px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="form.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="分类说明">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
        <div class="category-form-row">
          <el-form-item label="排序">
            <el-input-number v-model="form.sortOrder" :min="0" :max="2147483647" controls-position="right" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="form.status">
              <el-option label="启用" value="ACTIVE" />
              <el-option label="停用" value="INACTIVE" />
            </el-select>
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCategory">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.category-toolbar { display: flex; align-items: center; gap: 10px; }
.category-toolbar :deep(.el-select) { width: 140px; }
.category-table-wrap { width: 100%; overflow-x: auto; }
.category-alert { margin-bottom: 16px; }
.category-form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 0 20px; }
.category-form-row :deep(.el-select), .category-form-row :deep(.el-input-number) { width: 100%; }

@media (max-width: 760px) {
  .category-toolbar { align-items: stretch; flex-wrap: wrap; }
  .category-form-row { grid-template-columns: 1fr; }
  .property-category-page :deep(.panel-toolbar) { align-items: stretch; flex-direction: column; }
  .property-category-page :deep(.el-dialog) { width: 94vw !important; }
}
</style>
