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
  ElMessage,
  ElMessageBox,
  ElOption,
  ElOptionGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { todoApi } from '../api'
import TodoTopologyGraph from '../components/TodoTopologyGraph.vue'

const statusStages = [
  { key: 'CREATED', label: '已创建', type: 'info' },
  { key: 'PROCESSING', label: '办理中', type: 'warning' },
  { key: 'COMPLETED', label: '已完结', type: 'success' },
]
const taskStatusLabels = {
  TODO: '待处理',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}

const todos = ref([])
const categories = ref([])
const taskOptions = ref([])
const loading = ref(false)
const saving = ref(false)
const uploadingImage = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const statusFilter = ref('ALL')
const categoryFilter = ref('')

const dialogOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive({
  title: '',
  description: '',
  status: 'CREATED',
  category: '',
  imageUrl: '',
  dateRange: [],
  taskId: null,
})

const topologyOpen = ref(false)

const formRules = {
  title: [{ required: true, whitespace: true, message: '请输入待办标题', trigger: 'blur' }],
}

const categoryOptions = computed(() => {
  const names = new Set(categories.value)
  for (const todo of todos.value) {
    if (todo.category) names.add(todo.category)
  }
  if (form.category) names.add(form.category)
  return [...names]
})

const filteredTodos = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return todos.value.filter((item) => {
    if (statusFilter.value !== 'ALL' && item.status !== statusFilter.value) return false
    if (categoryFilter.value && item.category !== categoryFilter.value) return false
    if (!kw) return true
    return [
      item.title,
      item.description,
      item.category,
      item.taskName,
      item.projectName,
    ].some((value) => String(value || '').toLowerCase().includes(kw))
  })
})

const statusCounts = computed(() => {
  const counts = { CREATED: 0, PROCESSING: 0, COMPLETED: 0 }
  for (const todo of filteredTodos.value) {
    if (counts[todo.status] != null) counts[todo.status] += 1
  }
  return counts
})

const boundCount = computed(() => filteredTodos.value.filter((item) => Boolean(item.taskId && item.taskName)).length)

const taskOptionGroups = computed(() => {
  const groups = new Map()
  for (const option of taskOptions.value) {
    const key = option.projectName || '未命名项目'
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key).push(option)
  }
  return [...groups.entries()].map(([projectName, options]) => ({ projectName, options }))
})

function statusMeta(status) {
  return statusStages.find((item) => item.key === status) || { key: status, label: status || '未知状态', type: 'info' }
}

function taskStatusLabel(status) {
  return taskStatusLabels[status] || status || '未知状态'
}

function formatDateRange(startDate, endDate) {
  if (!startDate && !endDate) return '未设置'
  if (startDate && endDate) return `${startDate} ~ ${endDate}`
  return startDate || endDate
}

function formatTime(value) {
  if (!value) return '—'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ').slice(0, 16)
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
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

function showTodoResult(fallbackMessage, todo) {
  const syncMessage = todo?.taskSyncMessage
  if (!syncMessage) {
    ElMessage.success(fallbackMessage)
    return
  }
  const failed = syncMessage.includes('未同步完成') || syncMessage.includes('同步失败')
  ElMessage({
    type: failed ? 'warning' : 'success',
    message: syncMessage,
    duration: 4500,
  })
}

async function loadAll() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [todoRows, categoryRows, optionRows] = await Promise.all([
      todoApi.list(),
      todoApi.categories().catch(() => []),
      todoApi.taskOptions().catch(() => []),
    ])
    todos.value = todoRows || []
    categories.value = categoryRows || []
    taskOptions.value = optionRows || []
  } catch (error) {
    errorMessage.value = error.message || '待办数据加载失败'
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  keyword.value = ''
  statusFilter.value = 'ALL'
  categoryFilter.value = ''
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    title: '',
    description: '',
    status: 'CREATED',
    category: '',
    imageUrl: '',
    dateRange: [],
    taskId: null,
  })
  dialogOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '',
    description: row.description || '',
    status: row.status || 'CREATED',
    category: row.category || '',
    imageUrl: row.imageUrl || '',
    dateRange: row.startDate && row.endDate ? [row.startDate, row.endDate] : [],
    taskId: row.taskId ?? null,
  })
  dialogOpen.value = true
}

async function uploadImage(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 5_000_000) {
    ElMessage.warning('待办图片不能超过 5 MB')
    return
  }
  const data = new FormData()
  data.append('file', file)
  uploadingImage.value = true
  try {
    form.imageUrl = await todoApi.uploadImage(data)
    ElMessage.success('图片上传成功')
  } catch (error) {
    ElMessage.error(error.message || '图片上传失败')
  } finally {
    uploadingImage.value = false
  }
}

async function saveTodo() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  const dateRange = Array.isArray(form.dateRange) ? form.dateRange : []
  const payload = {
    title: form.title.trim(),
    description: form.description.trim() || null,
    status: form.status,
    category: form.category || null,
    imageUrl: form.imageUrl.trim() || null,
    startDate: dateRange.length === 2 ? dateRange[0] : null,
    endDate: dateRange.length === 2 ? dateRange[1] : null,
    taskId: form.taskId ?? null,
  }
  try {
    if (editingId.value) {
      const updated = await todoApi.update(editingId.value, payload)
      showTodoResult('待办已更新', updated)
    } else {
      const created = await todoApi.create(payload)
      showTodoResult('待办已创建', created)
    }
    dialogOpen.value = false
    await loadAll()
  } catch (error) {
    ElMessage.error(error.message || '待办保存失败')
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, status) {
  try {
    const updated = await todoApi.updateStatus(row.id, status)
    todos.value = todos.value.map((item) => (
      item.id === row.id ? (updated || { ...item, status }) : item
    ))
    showTodoResult(`待办已标记为「${statusMeta(status).label}」`, updated)
  } catch (error) {
    ElMessage.error(error.message || '待办状态更新失败')
  }
}

async function deleteTodo(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除待办“${row.title}”吗？删除后不可恢复。`,
      '删除待办',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  try {
    await todoApi.delete(row.id)
    todos.value = todos.value.filter((item) => item.id !== row.id)
    ElMessage.success('待办已删除')
  } catch (error) {
    ElMessage.error(error.message || '待办删除失败')
  }
}

onMounted(() => {
  loadAll()
})
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">TODO MANAGEMENT</p>
        <h1>待办管理</h1>
        <p class="page-description">
          管理个人待办事项（仅创建人本人可见）：支持已创建 / 办理中 / 已完结状态流转、分类、
          日期范围、图片以及可选的关联项目事务。
        </p>
      </div>
      <div class="todo-heading-actions">
        <el-button @click="topologyOpen = true">状态拓扑图</el-button>
        <el-button type="primary" @click="openCreate">新建待办</el-button>
      </div>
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
          <strong>{{ filteredTodos.length }} 条待办</strong>
          <small>
            已创建 {{ statusCounts.CREATED }} · 办理中 {{ statusCounts.PROCESSING }} ·
            已完结 {{ statusCounts.COMPLETED }} · 已绑定事务 {{ boundCount }}
          </small>
        </div>
        <div class="toolbar-filters">
          <el-input
            v-model="keyword"
            clearable
            placeholder="搜索标题 / 描述 / 分类 / 事务"
            class="search-input"
          />
          <el-select v-model="statusFilter" class="todo-filter-select">
            <el-option label="全部状态" value="ALL" />
            <el-option
              v-for="item in statusStages"
              :key="item.key"
              :label="item.label"
              :value="item.key"
            />
          </el-select>
          <el-select v-model="categoryFilter" clearable placeholder="全部分类" class="todo-filter-select">
            <el-option v-for="name in categoryOptions" :key="name" :label="name" :value="name" />
          </el-select>
          <el-button :loading="loading" @click="loadAll()">刷新</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>

      <el-table v-loading="loading" height="100%" :data="filteredTodos" row-key="id">
        <el-table-column label="待办事项" min-width="240">
          <template #default="{ row }">
            <div class="cell-main">{{ row.title }}</div>
            <div v-if="row.description" class="cell-sub todo-desc">{{ row.description }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.status).type" effect="light">
              {{ statusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.category" type="info" effect="plain">{{ row.category }}</el-tag>
            <span v-else class="cell-sub">未分类</span>
          </template>
        </el-table-column>
        <el-table-column label="日期范围" width="185">
          <template #default="{ row }">{{ formatDateRange(row.startDate, row.endDate) }}</template>
        </el-table-column>
        <el-table-column label="绑定事务" min-width="210">
          <template #default="{ row }">
            <template v-if="row.taskId && row.taskName">
              <div class="cell-main">{{ row.taskName }}</div>
              <div class="cell-sub">
                {{ row.projectName || '未知项目' }}
                <el-tag v-if="row.taskStatus" size="small" effect="plain" class="todo-task-tag">
                  {{ taskStatusLabel(row.taskStatus) }}
                </el-tag>
              </div>
            </template>
            <span v-else class="cell-sub">未绑定事务</span>
          </template>
        </el-table-column>
        <el-table-column label="图片" width="88" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.imageUrl"
              :src="resolveImageUrl(row.imageUrl)"
              :preview-src-list="[resolveImageUrl(row.imageUrl)]"
              preview-teleported
              fit="cover"
              class="todo-thumb"
            />
            <span v-else class="cell-sub">—</span>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'CREATED'"
              link
              type="warning"
              @click="changeStatus(row, 'PROCESSING')"
            >开始办理</el-button>
            <el-button
              v-else-if="row.status === 'PROCESSING'"
              link
              type="success"
              @click="changeStatus(row, 'COMPLETED')"
            >完结</el-button>
            <el-button
              v-else
              link
              type="info"
              @click="changeStatus(row, 'PROCESSING')"
            >重新办理</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="deleteTodo(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无待办，点击右上角「新建待办」开始记录" />
        </template>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑待办' : '新建待办'"
      width="min(700px, 94vw)"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <el-form-item label="待办标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="请输入待办标题" />
        </el-form-item>
        <el-form-item label="待办描述">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="5000"
            show-word-limit
            placeholder="选填，补充待办的具体内容或要求"
          />
        </el-form-item>
        <div class="todo-form-grid">
          <el-form-item label="状态">
            <el-select v-model="form.status" class="todo-full">
              <el-option
                v-for="item in statusStages"
                :key="item.key"
                :label="item.label"
                :value="item.key"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="分类">
            <el-select v-model="form.category" clearable filterable placeholder="不分类" class="todo-full">
              <el-option v-for="name in categoryOptions" :key="name" :label="name" :value="name" />
            </el-select>
          </el-form-item>
          <el-form-item label="日期范围" class="todo-form-span">
            <el-date-picker
              v-model="form.dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              range-separator="至"
              class="todo-full"
            />
          </el-form-item>
          <el-form-item label="绑定事务（可选）" class="todo-form-span">
            <el-select
              v-model="form.taskId"
              clearable
              filterable
              placeholder="可不绑定事务"
              class="todo-full"
            >
              <el-option-group
                v-for="group in taskOptionGroups"
                :key="group.projectName"
                :label="group.projectName"
              >
                <el-option
                  v-for="option in group.options"
                  :key="option.id"
                  :label="`${option.path}（${taskStatusLabel(option.status)}）`"
                  :value="option.id"
                />
              </el-option-group>
            </el-select>
            <p class="todo-help">
              仅展示当前账号可见且所属项目未归档的事务，可不绑定。
            </p>
          </el-form-item>
          <el-form-item label="图片（上传或外部链接）" class="todo-form-span">
            <div class="todo-image-editor">
              <el-input
                v-model="form.imageUrl"
                maxlength="500"
                clearable
                placeholder="可粘贴 http(s) 图片地址，或点击右侧上传本地图片"
              />
              <label class="todo-upload-btn" :class="{ 'is-loading': uploadingImage }">
                {{ uploadingImage ? '上传中…' : '上传图片' }}
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/gif"
                  :disabled="uploadingImage"
                  @change="uploadImage"
                />
              </label>
            </div>
            <p class="todo-help">支持 PNG / JPG / GIF，单张不超过 5 MB；也可直接填写外部图片链接。</p>
            <div v-if="form.imageUrl" class="todo-image-preview">
              <el-image
                :src="resolveImageUrl(form.imageUrl)"
                :preview-src-list="[resolveImageUrl(form.imageUrl)]"
                preview-teleported
                fit="cover"
              />
            </div>
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveTodo">
          {{ editingId ? '保存待办' : '创建待办' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="topologyOpen"
      title="待办状态拓扑"
      width="min(1220px, 96vw)"
      destroy-on-close
    >
      <TodoTopologyGraph :items="filteredTodos" />
    </el-dialog>
  </section>
</template>

<style scoped>
.todo-heading-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.todo-filter-select {
  width: 128px;
}

.todo-desc {
  max-width: 360px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.todo-task-tag {
  margin-left: 6px;
}

.todo-thumb {
  width: 46px;
  height: 46px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}

.todo-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

.todo-form-span {
  grid-column: 1 / -1;
}

.todo-full {
  width: 100%;
}

.todo-help {
  width: 100%;
  margin: 6px 0 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
}

.todo-image-editor {
  display: flex;
  gap: 10px;
  width: 100%;
}

.todo-image-editor .el-input {
  flex: 1 1 0;
}

.todo-upload-btn {
  position: relative;
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  height: 32px;
  padding: 0 14px;
  overflow: hidden;
  border: 1px solid #c6d2e4;
  border-radius: 8px;
  background: #fff;
  color: #334155;
  font-size: 13px;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.2s ease;
}

.todo-upload-btn:hover {
  border-color: #4f6ef7;
  background: #f1f5ff;
  color: #4f6ef7;
}

.todo-upload-btn.is-loading {
  opacity: 0.6;
  pointer-events: none;
}

.todo-upload-btn input[type='file'] {
  display: none;
}

.todo-image-preview .el-image {
  width: 150px;
  height: 100px;
  margin-top: 10px;
  overflow: hidden;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
}

@media (max-width: 700px) {
  .todo-form-grid {
    grid-template-columns: 1fr;
  }

  .todo-image-editor {
    flex-wrap: wrap;
  }
}
</style>
