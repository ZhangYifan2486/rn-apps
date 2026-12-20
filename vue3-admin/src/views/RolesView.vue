<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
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
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTree,
} from 'element-plus'
import { agentApi, roleApi } from '../api'
import AgentRolePermissions from '../components/AgentRolePermissions.vue'

const aiEditor = ref(null)
const canConfigureAI = ref(false)
onMounted(async () => {
  try {
    canConfigureAI.value = Boolean((await agentApi.profile())?.canConfigure)
  } catch {
    canConfigureAI.value = false
  }
})

const roles = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchName = ref('')
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const permissionOpen = ref(false)
const editingId = ref(null)
const activeRole = ref(null)
const menuTree = ref([])
const checkedIds = ref([])
const errorMessage = ref('')
const roleFormRef = ref()
const treeRef = ref()
const roleForm = reactive({ name: '' })

const roleRules = {
  name: [
    { required: true, whitespace: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 64, message: '角色名称不能超过 64 个字符', trigger: 'blur' },
  ],
}

const menuTreeProps = {
  label: 'name',
  children: 'children',
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await roleApi.page({
      current: page,
      size: pageSize,
      name: searchName.value.trim() || undefined,
    })
    roles.value = result?.records || []
    current.value = Number(result?.current || page)
    total.value = Number(result?.total || 0)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  roleForm.name = ''
  errorMessage.value = ''
  dialogOpen.value = true
  nextTick(() => roleFormRef.value?.clearValidate())
}

function openEdit(role) {
  editingId.value = role.id
  roleForm.name = role.name || ''
  errorMessage.value = ''
  dialogOpen.value = true
  nextTick(() => roleFormRef.value?.clearValidate())
}

async function saveRole() {
  if (!roleFormRef.value) return
  try {
    await roleFormRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    if (editingId.value) {
      await roleApi.update(editingId.value, { name: roleForm.name.trim() })
      dialogOpen.value = false
      ElMessage.success('角色信息已更新')
      await loadPage(current.value)
    } else {
      const created = await roleApi.create({ name: roleForm.name.trim(), menuIds: [] })
      dialogOpen.value = false
      ElMessage.success('角色已创建，请配置菜单权限')
      await loadPage(1)
      await openMenuEditor(created)
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function openMenuEditor(role) {
  activeRole.value = role
  errorMessage.value = ''
  try {
    const result = await roleApi.menuTree(role.id)
    menuTree.value = result?.menuTree || []
    checkedIds.value = (result?.checkedMenuIds || []).map(Number)
    permissionOpen.value = true
    await nextTick()
    treeRef.value?.setCheckedKeys(checkedIds.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

function updateCheckedIds(_node, state) {
  checkedIds.value = state.checkedKeys.map(Number)
}

function clearMenuSelection() {
  checkedIds.value = []
  treeRef.value?.setCheckedKeys([])
}

function assignedMenuCount(role) {
  try {
    const menuIds = JSON.parse(role.menu || '[]')
    return Array.isArray(menuIds) ? menuIds.length : '—'
  } catch {
    return '需重新配置'
  }
}

async function saveMenus() {
  saving.value = true
  errorMessage.value = ''
  try {
    await roleApi.updateMenus(activeRole.value.id, checkedIds.value)
    permissionOpen.value = false
    ElMessage.success(`已更新“${activeRole.value.name}”的菜单权限`)
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function removeRole(role) {
  try {
    await ElMessageBox.confirm(`确定删除角色“${role.name}”吗？`, '删除角色', {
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
    await roleApi.delete(role.id)
    ElMessage.success('角色已删除')
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
      <div class="page-heading">
        <div>
          <span class="eyebrow">ROLES &amp; PERMISSIONS</span>
          <h1>角色管理</h1>
          <p>创建角色，并使用菜单树配置登录后可见的页面。</p>
        </div>
        <el-button type="primary" @click="openCreate">新增角色</el-button>
      </div>

      <div class="stats-row">
        <el-card shadow="never" class="mini-stat">
          <span>角色总数</span>
          <strong>{{ total }}</strong>
        </el-card>
        <el-card shadow="never" class="mini-stat">
          <span>权限配置</span>
          <strong>菜单树</strong>
        </el-card>
        <el-card shadow="never" class="mini-stat mini-stat-note">
          <span>删除保护</span>
          <strong>已分配人员不可删除</strong>
        </el-card>
      </div>

      <el-card shadow="never" class="panel role-table-card">
        <div class="panel-toolbar">
          <div>
            <h2>角色列表</h2>
            <p>菜单控制导航和 AI 可用范围。系统管理员可按角色配置 AI 操作权限。</p>
          </div>
          <div class="inline-search">
            <el-input
              v-model="searchName"
              clearable
              placeholder="搜索角色名称"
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
          class="role-alert"
        />

        <div class="role-table-wrap">
          <el-table height="100%" v-if="!loading || roles.length" :data="roles" row-key="id" stripe>
            <el-table-column prop="id" label="ID" width="90" />
            <el-table-column prop="name" label="角色名称" min-width="180" />
            <el-table-column label="已勾选菜单" width="140">
              <template #default="{ row }">
                <el-tag type="info" effect="plain">{{ assignedMenuCount(row) }} 项</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" min-width="320" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openMenuEditor(row)">配置菜单</el-button>
                <el-button v-if="canConfigureAI" link type="primary" @click="aiEditor.open(row)">AI 权限</el-button>
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="removeRole(row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="还没有角色，创建后即可配置菜单权限。" />
            </template>
          </el-table>
          <el-empty v-else description="正在加载角色..." />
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
        :title="editingId ? '编辑角色' : '新增角色'"
        width="460px"
        destroy-on-close
      >
        <el-form
          ref="roleFormRef"
          :model="roleForm"
          :rules="roleRules"
          label-position="top"
          @submit.prevent
        >
          <el-form-item label="角色名称" prop="name">
            <el-input
              v-model="roleForm.name"
              maxlength="64"
              show-word-limit
              placeholder="例如：系统管理员"
              @keyup.enter="saveRole"
            />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="dialogOpen = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveRole">保存角色</el-button>
        </template>
      </el-dialog>

      <el-dialog
        v-model="permissionOpen"
        title="配置菜单权限"
        width="720px"
        destroy-on-close
      >
        <div class="permission-summary">
          <span>{{ activeRole?.name }} · {{ checkedIds.length }} 项已勾选</span>
          <el-button link type="primary" @click="clearMenuSelection">清空选择</el-button>
        </div>
        <p class="permission-help">按节点独立勾选。选择子菜单时，前端导航会自动显示必要的父级。</p>
        <div class="permission-tree-wrap">
          <el-tree
            v-if="menuTree.length"
            ref="treeRef"
            :data="menuTree"
            :props="menuTreeProps"
            node-key="id"
            show-checkbox
            check-strictly
            default-expand-all
            :expand-on-click-node="false"
            :default-checked-keys="checkedIds"
            @check="updateCheckedIds"
          >
            <template #default="{ data }">
              <span class="role-tree-node">
                <span>{{ data.name }}</span>
                <el-tag size="small" effect="plain">L{{ data.menuLevel }}</el-tag>
                <el-tag v-if="!data.status" size="small" type="info">已停用</el-tag>
                <el-tag v-else-if="!data.visible" size="small" type="warning">已隐藏</el-tag>
              </span>
            </template>
          </el-tree>
          <el-empty v-else description="暂无菜单，请先在菜单管理中添加。" />
        </div>
        <el-alert
          v-if="errorMessage"
          :title="errorMessage"
          type="error"
          show-icon
          :closable="false"
          class="role-alert"
        />
        <template #footer>
          <el-button @click="permissionOpen = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveMenus">保存权限</el-button>
        </template>
      </el-dialog>
    <AgentRolePermissions v-if="canConfigureAI" ref="aiEditor" />
  </section>
</template>
