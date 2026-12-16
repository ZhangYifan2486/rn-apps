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
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { adminApi, roleApi } from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const records = ref([])
const roles = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchName = ref('')
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const editingId = ref(null)
const errorMessage = ref('')
const formRef = ref()
const form = reactive({ username: '', password: '', role: '' })

const formRules = computed(() => ({
  username: [{ required: true, whitespace: true, message: '请输入登录用户名', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: editingId.value && !form.password
    ? []
    : [
        { required: !editingId.value, message: '请输入初始密码', trigger: 'blur' },
        { min: 6, max: 64, message: '密码长度须为 6 至 64 位', trigger: 'blur' },
      ],
}))

function roleName(roleId) {
  return roles.value.find((role) => Number(role.id) === Number(roleId))?.name || `角色 #${roleId ?? '—'}`
}

async function loadRoles() {
  const result = await roleApi.page({ current: 1, size: 100 })
  roles.value = result?.records || []
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await adminApi.page({
      current: page,
      size: pageSize,
      username: searchName.value.trim() || undefined,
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

async function reload() {
  try {
    await loadRoles()
  } catch (error) {
    errorMessage.value = error.message
  }
  await loadPage(1)
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { username: '', password: '', role: roles.value[0]?.id ?? '' })
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(admin) {
  editingId.value = admin.id
  Object.assign(form, { username: admin.username || '', password: '', role: admin.role ?? '' })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function save() {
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
      username: form.username.trim(),
      role: Number(form.role),
      password: form.password || undefined,
    }
    if (editingId.value) {
      await adminApi.update(editingId.value, payload)
      ElMessage.success('管理员信息已更新')
    } else {
      await adminApi.create(payload)
      ElMessage.success('管理员账号已创建')
    }
    dialogOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function confirmDelete(admin) {
  if (admin.username === auth.username) {
    errorMessage.value = '不能删除当前登录账号'
    return
  }
  try {
    await ElMessageBox.confirm(`确定删除管理员“${admin.username}”吗？`, '删除管理员', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  errorMessage.value = ''
  try {
    await adminApi.delete(admin.id)
    ElMessage.success('管理员账号已删除')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(reload)
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">ADMIN ACCOUNTS</span>
        <h1>管理员账号</h1>
        <p>管理后台登录账号并为管理员分配角色。</p>
      </div>
      <el-button type="primary" :disabled="!roles.length" @click="openCreate">新增管理员</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>管理员总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>可分配角色</span><strong>{{ roles.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>登录密码</span><strong>加密存储</strong></el-card>
    </div>

    <el-card shadow="never" class="panel staff-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>管理员列表</h2>
          <p>编辑时密码留空表示不修改；当前登录账号不可删除。</p>
        </div>
        <div class="inline-search">
          <el-input
            v-model="searchName"
            clearable
            placeholder="搜索用户名"
            @keyup.enter="loadPage(1)"
          />
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="staff-alert"
      />

      <div class="staff-table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="ID" width="82" />
          <el-table-column prop="username" label="用户名" min-width="180">
            <template #default="{ row }">
              <span>{{ row.username }}</span>
              <el-tag v-if="row.username === auth.username" size="small" type="success" class="account-self-tag">
                当前账号
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="角色" min-width="160">
            <template #default="{ row }">{{ roleName(row.role) }}</template>
          </el-table-column>
          <el-table-column label="最近更新" min-width="180">
            <template #default="{ row }">{{ row.updatedAt || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="right" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button
                link
                type="danger"
                :disabled="row.username === auth.username"
                @click="confirmDelete(row)"
              >删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="没有找到管理员账号" />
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

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑管理员' : '新增管理员'"
      width="520px"
      destroy-on-close
    >
      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="staff-alert"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <el-form-item label="登录用户名" prop="username">
          <el-input v-model="form.username" maxlength="64" autocomplete="username" />
        </el-form-item>
        <el-form-item :label="editingId ? '重置密码（可选）' : '初始密码'" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            maxlength="64"
            autocomplete="new-password"
            :placeholder="editingId ? '留空表示不修改' : '至少 6 位'"
          />
        </el-form-item>
        <el-form-item label="所属角色" prop="role">
          <el-select v-model="form.role" placeholder="请选择角色">
            <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
