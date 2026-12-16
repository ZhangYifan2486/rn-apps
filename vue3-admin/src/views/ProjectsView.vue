<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  ElButton,
  ElCard,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { useRouter } from 'vue-router'
import { projectTaskApi } from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const projects = ref([])
const loading = ref(false)
const dialogOpen = ref(false)
const saving = ref(false)
const form = ref({ name: '', description: '' })
const isAdmin = computed(() => auth.userType === 'ADMIN')
const statusLabels = { ACTIVE: '进行中', ARCHIVED: '已归档', DISCARDED: '已废弃' }

async function loadProjects() {
  loading.value = true
  try {
    projects.value = await projectTaskApi.projects()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = { name: '', description: '' }
  dialogOpen.value = true
}

async function createProject() {
  if (!form.value.name.trim()) {
    ElMessage.warning('请输入项目名称')
    return
  }
  saving.value = true
  try {
    await projectTaskApi.createProject(form.value)
    ElMessage.success('项目创建成功')
    dialogOpen.value = false
    await loadProjects()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function setStatus(project, status) {
  try {
    await ElMessageBox.confirm(`确认将项目“${project.name}”设为${statusLabels[status]}吗？`, '项目状态')
    await projectTaskApi.updateProjectStatus(project.id, status)
    ElMessage.success('项目状态已更新')
    await loadProjects()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function deleteProject(project) {
  try {
    await ElMessageBox.confirm(
      `永久删除“${project.name}”及其全部事务？此操作不可恢复。`,
      '永久删除项目',
      { type: 'warning', confirmButtonText: '永久删除' },
    )
    await projectTaskApi.deleteProject(project.id)
    ElMessage.success('项目已永久删除')
    await loadProjects()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function openTasks(project) {
  router.push({ name: 'tasks', query: { projectId: project.id } })
}

onMounted(loadProjects)
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">PROJECT SPACE</p>
        <h1>项目管理</h1>
        <p class="page-description">项目归档后保留历史事务，废弃项目可随时恢复为进行中。</p>
      </div>
      <el-button v-if="isAdmin" type="primary" @click="openCreate">新建项目</el-button>
    </header>

    <el-card class="surface-card" shadow="never">
      <el-table height="100%" v-loading="loading" :data="projects" row-key="id">
        <el-table-column prop="name" label="项目名称" min-width="180" />
        <el-table-column prop="description" label="说明" min-width="240" show-overflow-tooltip />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : row.status === 'DISCARDED' ? 'danger' : 'info'">
              {{ statusLabels[row.status] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdBy" label="创建人" width="140" />
        <el-table-column label="操作" width="310" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openTasks(row)">查看事务</el-button>
            <template v-if="isAdmin">
              <el-button
                v-if="row.status !== 'ACTIVE'"
                link
                type="success"
                @click="setStatus(row, 'ACTIVE')"
              >恢复</el-button>
              <el-button
                v-if="row.status === 'ACTIVE'"
                link
                @click="setStatus(row, 'ARCHIVED')"
              >归档</el-button>
              <el-button
                v-if="row.status !== 'DISCARDED'"
                link
                type="warning"
                @click="setStatus(row, 'DISCARDED')"
              >废弃</el-button>
              <el-button link type="danger" @click="deleteProject(row)">永久删除</el-button>
            </template>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="还没有项目" />
        </template>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogOpen" title="新建项目" width="520px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="项目名称" required>
          <el-input v-model="form.name" maxlength="150" show-word-limit />
        </el-form-item>
        <el-form-item label="项目说明">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createProject">创建项目</el-button>
      </template>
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
</style>
