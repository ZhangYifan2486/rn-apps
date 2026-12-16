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
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { departmentApi, roleApi, staffApi } from '../api'

const records = ref([])
const departments = ref([])
const roles = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchName = ref('')
const searchDept = ref('')
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const passwordDialogOpen = ref(false)
const rolesError = ref('')
const editingId = ref(null)
const passwordStaff = ref(null)
const errorMessage = ref('')
const staffFormRef = ref()
const passwordFormRef = ref()
const form = reactive({
  name: '',
  username: '',
  password: '',
  phone: '',
  idNumber: '',
  role: '',
  sex: '',
  dept: '',
  car: '',
  loginable: 0,
})
const passwordForm = reactive({ username: '', password: '' })

const staffRules = computed(() => ({
  name: [{ required: true, whitespace: true, message: '请输入员工姓名', trigger: 'blur' }],
  username: editingId.value || form.loginable !== 1
    ? []
    : [{ required: true, whitespace: true, message: '可登录员工必须设置用户名', trigger: 'blur' }],
  password: editingId.value || form.loginable !== 1
    ? []
    : [
        { required: true, message: '可登录员工必须设置初始密码', trigger: 'blur' },
        { min: 6, max: 64, message: '密码长度须为 6 至 64 位', trigger: 'blur' },
      ],
}))

const passwordRules = {
  username: [{ required: true, whitespace: true, message: '请输入登录用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度须为 6 至 64 位', trigger: 'blur' },
  ],
}

const missingDepartment = computed(() => (
  form.dept && !departments.value.some((department) => department.name === form.dept)
    ? form.dept
    : ''
))

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await staffApi.page({
      current: page,
      size: pageSize,
      name: searchName.value.trim() || undefined,
      dept: searchDept.value.trim() || undefined,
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

async function loadDepartments() {
  try {
    departments.value = await departmentApi.list() || []
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadRoles() {
  rolesError.value = ''
  try {
    const result = await roleApi.page({ current: 1, size: 1000 })
    roles.value = result?.records || []
  } catch (error) {
    rolesError.value = error.message
  }
}

function isKnownRole(roleId) {
  return roles.value.some((role) => String(role.id) === String(roleId))
}

function roleLabel(roleId) {
  if (!roleId) return '未配置系统角色'
  const role = roles.value.find((item) => String(item.id) === String(roleId))
  return role?.name || `${roleId}（未关联系统角色）`
}

function resetForm() {
  Object.assign(form, {
    name: '',
    username: '',
    password: '',
    phone: '',
    idNumber: '',
    role: '',
    sex: '',
    dept: '',
    car: '',
    loginable: 0,
  })
}

function openCreate() {
  editingId.value = null
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(staff) {
  editingId.value = staff.id
  Object.assign(form, {
    name: staff.name || '',
    username: staff.username || '',
    password: '',
    phone: staff.phone || '',
    idNumber: staff.idNumber || '',
    role: staff.role || '',
    sex: staff.sex || '',
    dept: staff.dept || '',
    car: staff.car || '',
    loginable: Number(staff.loginable) === 1 ? 1 : 0,
  })
  errorMessage.value = ''
  dialogOpen.value = true
}

async function saveStaff() {
  if (!staffFormRef.value) return
  try {
    await staffFormRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    if (editingId.value) {
      await staffApi.update(editingId.value, {
        name: form.name.trim(),
        phone: form.phone.trim(),
        idNumber: form.idNumber.trim(),
        role: form.role.trim(),
        sex: form.sex,
        dept: form.dept.trim(),
        car: form.car.trim(),
      })
      ElMessage.success('员工信息已更新')
    } else {
      const payload = {
        name: form.name.trim(),
        phone: form.phone.trim(),
        idNumber: form.idNumber.trim(),
        role: form.role.trim(),
        sex: form.sex,
        dept: form.dept.trim(),
        car: form.car.trim(),
        loginable: Number(form.loginable),
      }
      if (form.loginable === 1) {
        payload.username = form.username.trim()
        payload.password = form.password
      }
      await staffApi.create(payload)
      ElMessage.success('员工已创建')
    }
    dialogOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

function openPasswordDialog(staff) {
  passwordStaff.value = staff
  passwordForm.username = staff.username || ''
  passwordForm.password = ''
  errorMessage.value = ''
  passwordDialogOpen.value = true
}

async function savePassword() {
  if (!passwordFormRef.value) return
  try {
    await passwordFormRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    await staffApi.setPassword(passwordStaff.value.id, {
      username: passwordForm.username.trim(),
      password: passwordForm.password,
    })
    passwordDialogOpen.value = false
    ElMessage.success('员工登录账号已更新')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function confirmAction(message, title) {
  try {
    await ElMessageBox.confirm(message, title, {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    return true
  } catch (action) {
    if (action === 'cancel' || action === 'close') return false
    throw action
  }
}

async function disableLogin(staff) {
  if (!(await confirmAction(`确定禁用“${staff.name}”的登录账号吗？其现有登录会话也会失效。`, '禁用员工登录'))) return
  errorMessage.value = ''
  try {
    await staffApi.update(staff.id, { loginable: 0 })
    ElMessage.success('员工登录已禁用')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function removeStaff(staff) {
  if (!(await confirmAction(`确定删除员工“${staff.name}”吗？`, '删除员工'))) return
  errorMessage.value = ''
  try {
    await staffApi.delete(staff.id)
    ElMessage.success('员工已删除')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

function maskPhone(phone) {
  if (!phone) return '—'
  return phone.length > 7 ? `${phone.slice(0, 3)}****${phone.slice(-4)}` : phone
}

onMounted(() => Promise.all([loadPage(1), loadDepartments(), loadRoles()]))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">EMPLOYEE DIRECTORY</span>
        <h1>职员管理</h1>
        <p>维护员工资料与员工端登录账号；登录密码由服务端加密保存。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增职员</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>职员总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>登录状态</span><strong>可单独设置</strong></el-card>
    </div>

    <el-card shadow="never" class="panel staff-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>职员名册</h2>
          <p>可按姓名或部门筛选；停用登录不会删除员工资料。</p>
        </div>
        <div class="inline-search">
          <el-input v-model="searchName" clearable placeholder="员工姓名" @keyup.enter="loadPage(1)" />
          <el-input v-model="searchDept" clearable placeholder="所属部门" @keyup.enter="loadPage(1)" />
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
          <el-table-column prop="id" label="ID" width="72" />
          <el-table-column prop="name" label="姓名" min-width="110" />
          <el-table-column prop="dept" label="部门" min-width="120">
            <template #default="{ row }">{{ row.dept || '—' }}</template>
          </el-table-column>
          <el-table-column prop="role" label="系统角色" min-width="140">
            <template #default="{ row }">{{ roleLabel(row.role) }}</template>
          </el-table-column>
          <el-table-column label="联系电话" min-width="130">
            <template #default="{ row }">{{ maskPhone(row.phone) }}</template>
          </el-table-column>
          <el-table-column prop="username" label="登录用户名" min-width="130">
            <template #default="{ row }">{{ row.username || '—' }}</template>
          </el-table-column>
          <el-table-column label="登录状态" width="110">
            <template #default="{ row }">
              <el-tag :type="Number(row.loginable) === 1 ? 'success' : 'info'">
                {{ Number(row.loginable) === 1 ? '可登录' : '不可登录' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" min-width="310" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑资料</el-button>
              <el-button link type="primary" @click="openPasswordDialog(row)">
                {{ row.username ? '重置登录' : '设置登录' }}
              </el-button>
              <el-button
                v-if="Number(row.loginable) === 1"
                link
                type="warning"
                @click="disableLogin(row)"
              >禁用登录</el-button>
              <el-button link type="danger" @click="removeStaff(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无职员记录" />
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
      :title="editingId ? '编辑职员资料' : '新增职员'"
      width="720px"
      destroy-on-close
    >
      <el-alert
        v-if="rolesError"
        :title="`系统角色加载失败：${rolesError}`"
        type="error"
        show-icon
        :closable="false"
        class="staff-alert"
      />
      <el-form ref="staffFormRef" :model="form" :rules="staffRules" label-position="top">
        <div class="staff-form-grid">
          <el-form-item label="员工姓名" prop="name">
            <el-input v-model="form.name" maxlength="100" />
          </el-form-item>
          <el-form-item label="所属部门">
            <el-select v-model="form.dept" filterable placeholder="请选择部门">
              <el-option label="未分配" value="" />
              <el-option
                v-for="department in departments"
                :key="department.id"
                :label="department.name"
                :value="department.name"
                :disabled="department.status === false"
              />
              <el-option
                v-if="missingDepartment"
                :label="`${missingDepartment}（未建档）`"
                :value="missingDepartment"
                disabled
              />
            </el-select>
          </el-form-item>
          <el-form-item label="系统角色">
            <el-select v-model="form.role" filterable clearable placeholder="请选择系统角色">
              <el-option
                v-if="form.role && !isKnownRole(form.role)"
                :label="`${form.role}（未关联系统角色，请重新选择）`"
                :value="form.role"
                disabled
              />
              <el-option
                v-for="role in roles"
                :key="role.id"
                :label="role.name"
                :value="String(role.id)"
              />
            </el-select>
            <span class="staff-form-hint">职员菜单由所选系统角色的菜单权限决定。</span>
          </el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.sex" clearable placeholder="请选择">
              <el-option label="男" value="男" />
              <el-option label="女" value="女" />
              <el-option label="其他" value="其他" />
            </el-select>
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="form.phone" maxlength="32" />
          </el-form-item>
          <el-form-item label="身份证号">
            <el-input v-model="form.idNumber" maxlength="32" />
          </el-form-item>
          <el-form-item label="车牌号">
            <el-input v-model="form.car" maxlength="32" />
          </el-form-item>
          <el-form-item v-if="editingId" label="员工端登录">
            <el-tag :type="form.loginable === 1 ? 'success' : 'info'">
              {{ form.loginable === 1 ? '可登录' : '不可登录' }}
            </el-tag>
            <span class="staff-form-hint">状态与密码通过单独操作维护</span>
          </el-form-item>
          <template v-else>
            <el-form-item label="允许员工端登录">
              <el-switch
                v-model="form.loginable"
                :active-value="1"
                :inactive-value="0"
                active-text="允许"
                inactive-text="不允许"
              />
            </el-form-item>
            <template v-if="form.loginable === 1">
              <el-form-item label="登录用户名" prop="username">
                <el-input v-model="form.username" maxlength="100" autocomplete="off" />
              </el-form-item>
              <el-form-item label="初始密码" prop="password">
                <el-input
                  v-model="form.password"
                  type="password"
                  show-password
                  maxlength="64"
                  autocomplete="new-password"
                />
              </el-form-item>
            </template>
          </template>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveStaff">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="passwordDialogOpen" title="设置员工端登录" width="480px" destroy-on-close>
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-position="top">
        <el-form-item label="员工" >
          <el-input :model-value="passwordStaff?.name || ''" disabled />
        </el-form-item>
        <el-form-item label="登录用户名" prop="username">
          <el-input v-model="passwordForm.username" maxlength="100" autocomplete="off" />
        </el-form-item>
        <el-form-item label="新密码" prop="password">
          <el-input
            v-model="passwordForm.password"
            type="password"
            show-password
            maxlength="64"
            autocomplete="new-password"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePassword">保存登录账号</el-button>
      </template>
    </el-dialog>
  </section>
</template>
