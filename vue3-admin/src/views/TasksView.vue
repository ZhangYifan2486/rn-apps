<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  ElButton,
  ElCard,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { projectTaskApi } from '../api'
import TaskTopologyGraph from '../components/TaskTopologyGraph.vue'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const auth = useAuthStore()
const projects = ref([])
const staffOptions = ref([])
const tasks = ref([])
const selectedProjectId = ref(null)
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const graphOpen = ref(false)
const graphRoot = ref(null)
const editingId = ref(null)
const form = reactive(emptyForm())

const isAdmin = computed(() => auth.userType === 'ADMIN')
const selectedProject = computed(() => projects.value.find((project) => project.id === selectedProjectId.value))
const flatTasks = computed(() => {
  const rows = []
  function visit(nodes, depth = 0) {
    for (const task of nodes) {
      const { children, ...rest } = task
      rows.push({ ...rest, depth })
      visit(children || [], depth + 1)
    }
  }
  visit(tasks.value)
  return rows
})
const parentOptions = computed(() => flatTasks.value.filter((task) => canControl(task)
  && !['COMPLETED', 'CANCELLED'].includes(task.status)))
const statusLabels = { TODO: '待处理', IN_PROGRESS: '进行中', COMPLETED: '已完成', CANCELLED: '已取消' }

function emptyForm() {
  return {
    projectId: null,
    parentId: null,
    relationType: 'CHILD',
    name: '',
    detail: '',
    description: '',
    ownerStaffId: null,
    participantStaffIds: [],
    startDate: '',
    endDate: '',
    status: 'TODO',
  }
}

function flattenTree(nodes) {
  return nodes.flatMap((task) => [task, ...flattenTree(task.children || [])])
}

async function loadInitial() {
  loading.value = true
  try {
    const [projectRows, staffRows, currentRow] = await Promise.all([
      projectTaskApi.projects(),
      projectTaskApi.staffOptions(),
      projectTaskApi.currentProject().catch(() => null),
    ])
    const visibleProjects = projectRows.filter((project) => project.status !== 'ARCHIVED')
    projects.value = visibleProjects
    staffOptions.value = staffRows
    const requestedId = Number(route.query.projectId)
    const savedId = currentRow?.id ?? null
    const findVisibleId = (id) => visibleProjects.find((project) => project.id === id)?.id
    selectedProjectId.value = findVisibleId(requestedId)
      ?? findVisibleId(savedId)
      ?? visibleProjects[0]?.id
      ?? null
    if (selectedProjectId.value && selectedProjectId.value !== savedId) {
      saveCurrentProject(selectedProjectId.value)
    }
    await loadTasks()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function saveCurrentProject(projectId) {
  try {
    await projectTaskApi.updateCurrentProject(projectId)
  } catch (error) {
    ElMessage.error(error.message || '当前项目保存失败')
  }
}

async function handleProjectChange(projectId) {
  if (projectId) await saveCurrentProject(projectId)
  await loadTasks()
}

async function loadTasks() {
  if (!selectedProjectId.value) {
    tasks.value = []
    return
  }
  loading.value = true
  try {
    tasks.value = await projectTaskApi.tasks(selectedProjectId.value)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function canControl(task) {
  return isAdmin.value
    || task.ownerStaffId === auth.userId
    || task.participantStaffIds?.includes(auth.userId)
}

function staffName(id) {
  return staffOptions.value.find((staff) => staff.id === id)?.name || '未分配'
}

function openCreate(parent = null) {
  Object.assign(form, emptyForm(), {
    projectId: selectedProjectId.value,
    parentId: parent?.id ?? null,
    relationType: parent ? 'CHILD' : 'TOP_LEVEL',
    ownerStaffId: isAdmin.value ? null : auth.userId,
    participantStaffIds: isAdmin.value ? [] : [auth.userId],
  })
  editingId.value = null
  dialogOpen.value = true
}

function openEdit(task) {
  Object.assign(form, emptyForm(), {
    projectId: selectedProjectId.value,
    parentId: task.parentId,
    relationType: task.relationType,
    name: task.name,
    detail: task.detail || '',
    description: task.description || '',
    ownerStaffId: task.ownerStaffId,
    participantStaffIds: [...(task.participantStaffIds || [])],
    startDate: task.startDate || '',
    endDate: task.endDate || '',
    status: task.status,
  })
  editingId.value = task.id
  dialogOpen.value = true
}

async function saveTask() {
  if (!form.name.trim()) {
    ElMessage.warning('请输入事务名称')
    return
  }
  if (!form.ownerStaffId) {
    ElMessage.warning('请选择负责人')
    return
  }
  const payload = {
    ...form,
    projectId: selectedProjectId.value,
    participantStaffIds: [...new Set([...(form.participantStaffIds || []), form.ownerStaffId])],
  }
  saving.value = true
  try {
    if (editingId.value) {
      await projectTaskApi.updateTask(editingId.value, payload)
      ElMessage.success('事务已更新')
    } else {
      await projectTaskApi.createTask(payload)
      ElMessage.success('事务创建成功')
    }
    dialogOpen.value = false
    await loadTasks()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function completeTask(task) {
  try {
    await projectTaskApi.updateTaskStatus(task.id, 'COMPLETED')
    ElMessage.success('事务已完结')
    await loadTasks()
  } catch (error) {
    ElMessage.error(error.message)
  }
}

function showTopology(task) {
  const root = flattenTree(tasks.value).find((candidate) => candidate.id === task.id)
  if (root) {
    graphRoot.value = root
    graphOpen.value = true
  }
}

function allChildrenCompleted(task) {
  const source = flattenTree(tasks.value).find((candidate) => candidate.id === task.id)
  return (source?.children || []).every((child) => child.status === 'COMPLETED')
}

onMounted(loadInitial)
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">TASK TRACKING</p>
        <h1>事务管理</h1>
        <p class="page-description">从顶级事务进入拓扑视图，追踪子事务与分支进度。</p>
      </div>
      <el-button
        type="primary"
        :disabled="!selectedProjectId || selectedProject?.status !== 'ACTIVE'"
        @click="openCreate()"
      >新建顶级事务</el-button>
    </header>

    <el-card class="surface-card" shadow="never">
      <div class="toolbar">
        <span class="toolbar-label">当前项目</span>
        <el-select
          v-model="selectedProjectId"
          placeholder="选择项目"
          class="project-select"
          @change="handleProjectChange"
        >
          <el-option
            v-for="project in projects"
            :key="project.id"
            :label="`${project.name}${project.status === 'ACTIVE' ? '' : '（已停用）'}`"
            :value="project.id"
          />
        </el-select>
        <el-tag v-if="selectedProject" :type="selectedProject.status === 'ACTIVE' ? 'success' : 'info'">
          {{ selectedProject.status === 'ACTIVE' ? '可新增事务' : '只读项目' }}
        </el-tag>
      </div>

      <el-table height="100%" v-loading="loading" :data="flatTasks" row-key="id" class="task-table">
        <el-table-column label="事务名称" min-width="230">
          <template #default="{ row }">
            <div
              class="task-name-cell"
              :class="{ 'is-root-task': !row.parentId }"
              :style="{ paddingLeft: `${row.depth * 22}px` }"
              @click="!row.parentId && showTopology(row)"
            >
              <span class="task-marker" :class="{ 'is-child': row.depth > 0 }"></span>
              <strong>{{ row.name }}</strong>
              <el-tag v-if="row.relationType === 'BRANCH'" size="small" effect="plain">分支</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="115">
          <template #default="{ row }">
            <el-tag :type="row.status === 'COMPLETED' ? 'success' : row.status === 'CANCELLED' ? 'info' : 'warning'">
              {{ statusLabels[row.status] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="负责人" width="120">
          <template #default="{ row }">{{ staffName(row.ownerStaffId) }}</template>
        </el-table-column>
        <el-table-column label="人员" min-width="170">
          <template #default="{ row }">
            {{ (row.participantStaffIds || []).map(staffName).join('、') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="日期" width="200">
          <template #default="{ row }">{{ row.startDate || '—' }} — {{ row.endDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="250" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="!row.parentId"
              link
              type="primary"
              @click="showTopology(row)"
            >拓扑图</el-button>
            <el-button
              v-if="canControl(row) && selectedProject?.status === 'ACTIVE'"
              link
              @click="openCreate(row)"
            >派生</el-button>
            <el-button v-if="canControl(row)" link @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="canControl(row) && row.status !== 'COMPLETED' && row.status !== 'CANCELLED'"
              link
              type="success"
              :disabled="!allChildrenCompleted(row)"
              @click="completeTask(row)"
            >完结</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="此项目还没有可见事务" />
        </template>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑事务' : form.parentId ? '派生事务' : '新建顶级事务'"
      width="680px"
      destroy-on-close
    >
      <el-form label-position="top" class="task-form">
        <div class="form-grid">
          <el-form-item label="事务名称" required>
            <el-input v-model="form.name" maxlength="200" show-word-limit />
          </el-form-item>
          <el-form-item v-if="form.parentId && !editingId" label="派生方式">
            <el-select v-model="form.relationType">
              <el-option label="子事务" value="CHILD" />
              <el-option label="分支事务" value="BRANCH" />
            </el-select>
          </el-form-item>
          <el-form-item label="负责人" required>
            <el-select v-model="form.ownerStaffId" filterable placeholder="选择职员">
              <el-option v-for="staff in staffOptions" :key="staff.id" :label="staff.name" :value="staff.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="参与职员">
            <el-select
              v-model="form.participantStaffIds"
              multiple
              filterable
              collapse-tags
              collapse-tags-tooltip
              placeholder="可多选"
            >
              <el-option v-for="staff in staffOptions" :key="staff.id" :label="staff.name" :value="staff.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期">
            <el-input v-model="form.startDate" type="date" />
          </el-form-item>
          <el-form-item label="结束日期">
            <el-input v-model="form.endDate" type="date" />
          </el-form-item>
          <el-form-item v-if="editingId" label="状态">
            <el-select v-model="form.status">
              <el-option label="待处理" value="TODO" />
              <el-option label="进行中" value="IN_PROGRESS" />
              <el-option label="已完成" value="COMPLETED" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
          </el-form-item>
          <el-form-item label="详情说明" class="form-wide">
            <el-input v-model="form.detail" type="textarea" :rows="3" maxlength="2000" show-word-limit />
          </el-form-item>
          <el-form-item label="补充描述" class="form-wide">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="2000" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveTask">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="graphOpen" title="事务拓扑图" width="min(1300px, 96vw)" top="4vh">
      <TaskTopologyGraph
        v-if="graphRoot && graphOpen"
        :key="graphRoot.id"
        :node="graphRoot"
        :staff-options="staffOptions"
      />
    </el-dialog>
  </section>
</template>

<style scoped>
.page-stack { display: grid; gap: 20px; }
.page-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
.page-heading h1 { margin: 0; color: #17243b; font-size: 26px; }
.eyebrow { margin: 0 0 8px; color: #4b5fc0; font-size: 11px; font-weight: 700; letter-spacing: .14em; }
.page-description { margin: 8px 0 0; color: #5c6675; font-size: 13px; }
.surface-card { border: 1px solid #e8edf5; border-radius: 16px; }
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 18px; }
.toolbar-label { color: #65738b; font-size: 13px; }
.project-select { width: min(360px, 60vw); }
.task-name-cell { display: flex; align-items: center; gap: 9px; min-height: 28px; }
.task-name-cell.is-root-task { cursor: pointer; }
.task-name-cell.is-root-task:hover strong { color: #527ee7; }
.task-name-cell strong { color: #23334e; font-size: 13px; }
.task-marker { width: 7px; height: 7px; border-radius: 50%; background: #527ee7; }
.task-marker.is-child { background: #85a1ce; }
.task-form .form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.form-grid .el-select { width: 100%; }
.form-wide { grid-column: 1 / -1; }
@media (max-width: 700px) {
  .page-heading { align-items: flex-start; flex-direction: column; }
  .task-form .form-grid { grid-template-columns: 1fr; }
  .form-wide { grid-column: auto; }
}
</style>
