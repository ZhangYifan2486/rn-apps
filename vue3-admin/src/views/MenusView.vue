<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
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
  ElSkeleton,
  ElSwitch,
  ElTag,
  ElTree,
} from 'element-plus'
import { menuApi } from '../api'

const menuTree = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const editingId = ref(null)
const errorMessage = ref('')
const formRef = ref()
const form = reactive({
  parentId: 0,
  name: '',
  routeName: '',
  path: '',
  component: '',
  icon: '',
  menuLevel: 1,
  sortOrder: 0,
  status: true,
  visible: true,
  keepAlive: false,
  permission: '',
})

const rules = {
  name: [{ required: true, whitespace: true, message: '请输入菜单名称', trigger: 'blur' }],
  path: [{ required: true, whitespace: true, message: '请输入路由路径', trigger: 'blur' }],
}

function flatten(nodes, result = []) {
  for (const node of nodes) {
    result.push(node)
    flatten(node.children || [], result)
  }
  return result
}

const allMenus = computed(() => flatten(menuTree.value))
const editingNode = computed(() => allMenus.value.find((node) => Number(node.id) === Number(editingId.value)))

function descendantsOf(node, ids = new Set()) {
  for (const child of node.children || []) {
    ids.add(Number(child.id))
    descendantsOf(child, ids)
  }
  return ids
}

const parentOptions = computed(() => {
  const descendants = editingNode.value ? descendantsOf(editingNode.value) : new Set()
  return allMenus.value.filter((node) => {
    if (Number(node.menuLevel) >= 3) return false
    if (Number(node.id) === Number(editingId.value) || descendants.has(Number(node.id))) return false
    if (editingNode.value?.children?.length) {
      return Number(node.menuLevel) === Number(editingNode.value.menuLevel) - 1
    }
    return true
  })
})

watch(() => form.parentId, (parentId) => {
  if (Number(parentId) === 0) {
    form.menuLevel = 1
    return
  }
  const parent = allMenus.value.find((node) => Number(node.id) === Number(parentId))
  if (parent) form.menuLevel = Number(parent.menuLevel) + 1
})

async function loadTree() {
  loading.value = true
  errorMessage.value = ''
  try {
    menuTree.value = await menuApi.tree() || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    parentId: 0,
    name: '',
    routeName: '',
    path: '',
    component: '',
    icon: '',
    menuLevel: 1,
    sortOrder: 0,
    status: true,
    visible: true,
    keepAlive: false,
    permission: '',
  })
}

function openCreate() {
  editingId.value = null
  resetForm()
  errorMessage.value = ''
  dialogOpen.value = true
}

function openEdit(node) {
  editingId.value = node.id
  Object.assign(form, {
    parentId: Number(node.parentId ?? 0),
    name: node.name || '',
    routeName: node.routeName || '',
    path: node.path || '',
    component: node.component || '',
    icon: node.icon || '',
    menuLevel: Number(node.menuLevel || 1),
    sortOrder: node.sortOrder ?? 0,
    status: node.status !== false,
    visible: node.visible !== false,
    keepAlive: node.keepAlive === true,
    permission: node.permission || '',
  })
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
      parentId: Number(form.parentId),
      name: form.name.trim(),
      routeName: form.routeName.trim() || null,
      path: form.path.trim(),
      component: form.component.trim() || null,
      icon: form.icon.trim() || null,
      menuLevel: Number(form.menuLevel),
      sortOrder: Number(form.sortOrder) || 0,
      status: Boolean(form.status),
      visible: Boolean(form.visible),
      keepAlive: Boolean(form.keepAlive),
      permission: form.permission.trim() || null,
    }
    if (editingId.value) {
      await menuApi.update(editingId.value, payload)
      ElMessage.success('菜单已更新')
    } else {
      await menuApi.create(payload)
      ElMessage.success('菜单已添加')
    }
    dialogOpen.value = false
    await loadTree()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function remove(node) {
  if (node.children?.length) {
    ElMessage.warning('请先删除该菜单下的子菜单')
    return
  }
  try {
    await ElMessageBox.confirm(`确定删除菜单“${node.name}”吗？`, '删除菜单', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  try {
    await menuApi.delete(node.id)
    ElMessage.success('菜单已删除')
    await loadTree()
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(loadTree)
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">NAVIGATION BUILDER</span>
        <h1>菜单管理</h1>
        <p>维护最多三级的折叠菜单，角色授权后即可展示对应导航。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增菜单</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>菜单节点</span><strong>{{ allMenus.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>层级限制</span><strong>最多三级</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>删除规则</span><strong>请先删除子级</strong></el-card>
    </div>

    <el-card shadow="never" class="panel menu-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>导航结构</h2>
          <p>路径用于 Vue Router；组件字段填写页面组件路径。</p>
        </div>
        <el-button plain :loading="loading" @click="loadTree">刷新</el-button>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="staff-alert"
      />

      <div class="menu-tree-columns">
        <span>菜单名称 / 路径</span>
        <span>层级</span>
        <span>状态</span>
        <span>显示</span>
        <span>操作</span>
      </div>
      <div class="menu-tree-wrap">
        <el-tree
          v-if="menuTree.length"
          :data="menuTree"
          :props="{ label: 'name', children: 'children' }"
          node-key="id"
          default-expand-all
          :expand-on-click-node="false"
        >
          <template #default="{ data }">
            <div class="menu-tree-row">
              <span class="menu-tree-name">
                <span class="menu-node-icon">{{ data.icon || '◇' }}</span>
                <span class="menu-node-copy">
                  <strong>{{ data.name }}</strong>
                  <small>{{ data.path }}<template v-if="data.routeName"> · {{ data.routeName }}</template></small>
                </span>
              </span>
              <el-tag size="small" effect="plain">L{{ data.menuLevel }}</el-tag>
              <el-tag size="small" :type="data.status ? 'success' : 'info'">
                {{ data.status ? '启用' : '停用' }}
              </el-tag>
              <el-tag size="small" :type="data.visible ? 'primary' : 'info'">
                {{ data.visible ? '显示' : '隐藏' }}
              </el-tag>
              <span class="menu-row-actions">
                <el-button link type="primary" @click.stop="openEdit(data)">编辑</el-button>
                <el-button
                  link
                  type="danger"
                  :disabled="Boolean(data.children?.length)"
                  @click.stop="remove(data)"
                >删除</el-button>
              </span>
            </div>
          </template>
        </el-tree>
        <el-skeleton v-else-if="loading" :rows="4" animated />
        <el-empty v-else description="还没有菜单，请先新增一级菜单。" />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑菜单' : '新增菜单'"
      width="760px"
      destroy-on-close
    >
      <div class="menu-dialog-level">菜单层级：L{{ form.menuLevel }}</div>
      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="staff-alert"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="staff-form-grid">
          <el-form-item label="父级菜单">
            <el-select v-model="form.parentId">
              <el-option
                v-if="!editingNode?.children?.length || Number(editingNode.menuLevel) === 1"
                label="无（一级菜单）"
                :value="0"
              />
              <el-option
                v-for="parent in parentOptions"
                :key="parent.id"
                :label="`${'— '.repeat(parent.menuLevel)}${parent.name}`"
                :value="Number(parent.id)"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="菜单名称" prop="name">
            <el-input v-model="form.name" maxlength="100" />
          </el-form-item>
          <el-form-item label="路由路径" prop="path">
            <el-input v-model="form.path" maxlength="255" placeholder="/system/users" />
          </el-form-item>
          <el-form-item label="路由名称">
            <el-input v-model="form.routeName" maxlength="100" />
          </el-form-item>
          <el-form-item label="组件路径">
            <el-input v-model="form.component" maxlength="255" placeholder="views/users/index.vue" />
          </el-form-item>
          <el-form-item label="图标标识">
            <el-input v-model="form.icon" maxlength="100" />
          </el-form-item>
          <el-form-item label="排序值">
            <el-input-number v-model="form.sortOrder" :min="0" :max="2147483647" />
          </el-form-item>
          <el-form-item label="权限标识">
            <el-input v-model="form.permission" maxlength="100" placeholder="system:user:list" />
          </el-form-item>
          <el-form-item label="启用状态">
            <el-switch v-model="form.status" active-text="启用" inactive-text="停用" />
          </el-form-item>
          <el-form-item label="侧边栏显示">
            <el-switch v-model="form.visible" active-text="显示" inactive-text="隐藏" />
          </el-form-item>
          <el-form-item label="页面缓存">
            <el-switch v-model="form.keepAlive" active-text="缓存" inactive-text="不缓存" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存菜单</el-button>
      </template>
    </el-dialog>
  </section>
</template>
