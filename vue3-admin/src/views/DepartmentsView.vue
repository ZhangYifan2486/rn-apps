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
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { departmentApi } from '../api'

const departments = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const editingId = ref(null)
const errorMessage = ref('')
const formRef = ref()
const form = reactive({
  name: '',
  leader: '',
  phone: '',
  description: '',
  status: true,
  sortOrder: 0,
})

const activeCount = computed(() => departments.value.filter((department) => department.status).length)
const rules = {
  name: [
    { required: true, whitespace: true, message: '请输入部门名称', trigger: 'blur' },
    { max: 100, message: '部门名称不能超过 100 个字符', trigger: 'blur' },
  ],
}

async function loadDepartments() {
  loading.value = true
  errorMessage.value = ''
  try {
    departments.value = await departmentApi.list() || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    name: '',
    leader: '',
    phone: '',
    description: '',
    status: true,
    sortOrder: 0,
  })
}

function openCreate() {
  editingId.value = null
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(department) {
  editingId.value = department.id
  Object.assign(form, {
    name: department.name || '',
    leader: department.leader || '',
    phone: department.phone || '',
    description: department.description || '',
    status: department.status !== false,
    sortOrder: department.sortOrder || 0,
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function saveDepartment() {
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
      leader: form.leader.trim() || null,
      phone: form.phone.trim() || null,
      description: form.description.trim() || null,
      status: Boolean(form.status),
      sortOrder: Number(form.sortOrder) || 0,
    }
    if (editingId.value) {
      await departmentApi.update(editingId.value, payload)
      ElMessage.success('部门信息已更新')
    } else {
      await departmentApi.create(payload)
      ElMessage.success('部门已创建')
    }
    dialogOpen.value = false
    await loadDepartments()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function removeDepartment(department) {
  try {
    await ElMessageBox.confirm(
      `确定删除“${department.name}”吗？已有职员归属该部门时不能删除。`,
      '删除部门',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }

  errorMessage.value = ''
  try {
    await departmentApi.delete(department.id)
    ElMessage.success('部门已删除')
    await loadDepartments()
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(loadDepartments)
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">ORGANIZATION</span>
        <h1>部门管理</h1>
        <p>维护组织部门；修改部门名称会同步更新所属职员资料。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增部门</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>部门总数</span><strong>{{ departments.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>启用部门</span><strong>{{ activeCount }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>删除规则</span><strong>有职员时不可删除</strong></el-card>
    </div>

    <el-card shadow="never" class="panel department-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>部门列表</h2>
          <p>停用部门不会出现在职员资料的可选部门中。</p>
        </div>
        <el-button plain :loading="loading" @click="loadDepartments">刷新</el-button>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="department-alert"
      />

      <div class="department-table-wrap">
        <el-table height="100%" :data="departments" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="ID" width="72" />
          <el-table-column prop="name" label="部门名称" min-width="150" />
          <el-table-column prop="leader" label="负责人" min-width="120">
            <template #default="{ row }">{{ row.leader || '—' }}</template>
          </el-table-column>
          <el-table-column prop="phone" label="联系电话" min-width="140">
            <template #default="{ row }">{{ row.phone || '—' }}</template>
          </el-table-column>
          <el-table-column prop="description" label="部门说明" min-width="220">
            <template #default="{ row }">{{ row.description || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status ? 'success' : 'info'">
                {{ row.status ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="80" />
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeDepartment(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无部门数据" />
          </template>
        </el-table>
      </div>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑部门' : '新增部门'"
      width="680px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="department-form-grid">
          <el-form-item label="部门名称" prop="name">
            <el-input v-model="form.name" maxlength="100" />
          </el-form-item>
          <el-form-item label="部门负责人">
            <el-input v-model="form.leader" maxlength="100" />
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="form.phone" maxlength="32" />
          </el-form-item>
          <el-form-item label="排序值">
            <el-input-number v-model="form.sortOrder" :min="0" :max="2147483647" />
          </el-form-item>
          <el-form-item label="部门说明" class="department-form-span">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
          </el-form-item>
          <el-form-item label="部门状态">
            <el-switch v-model="form.status" active-text="启用" inactive-text="停用" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveDepartment">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
