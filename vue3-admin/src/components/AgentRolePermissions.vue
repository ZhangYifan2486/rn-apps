<script setup>
import { computed, ref } from 'vue'
import {
  ElButton, ElCheckbox, ElDialog, ElMessage, ElTable, ElTableColumn, ElTag,
} from 'element-plus'
import { agentApi } from '../api'

const actions = {
  READ: '查询', CREATE: '新增', UPDATE: '修改', DELETE: '删除',
  AUDIT: '审批', STATUS: '项目/事务状态', ARCHIVE: '归档', TRANSACT: '资金增减',
}
const visible = ref(false)
const role = ref(null)
const rows = ref([])
const saving = ref(false)
const enabled = computed(() => rows.value.filter((row) => row.visible))
const count = computed(() => enabled.value.reduce((n, row) => n + row.granted.length, 0))
let sequence = 0

async function open(target) {
  const request = ++sequence
  try {
    const data = await agentApi.permissions(target.id)
    if (request !== sequence) return
    role.value = target
    rows.value = data
    visible.value = true
  } catch (error) {
    ElMessage.error(error.message || '读取 AI 权限失败')
  }
}

function column(action) {
  const rows = enabled.value.filter(row => row.supported.includes(action))
  const selected = rows.filter(row => row.granted.includes(action)).length
  return { rows, all: rows.length > 0 && selected === rows.length, partial: selected > 0 && selected < rows.length }
}

function toggle(row, action, checked) {
  const next = new Set(row.granted)
  if (checked) next.add(action)
  else next.delete(action)
  row.granted = [...next]
}

function toggleColumn(action, checked) {
  for (const row of column(action).rows) toggle(row, action, checked)
}

function setReadOnly() {
  for (const row of enabled.value) row.granted = row.supported.includes('READ') ? ['READ'] : []
}

function clear() {
  for (const row of rows.value) row.granted = []
}

async function save() {
  if (saving.value) return
  saving.value = true
  try {
    const grants = enabled.value.flatMap(({ route, granted }) => granted.map((action) => ({ route, action })))
    await agentApi.savePermissions(role.value.id, grants)
    ElMessage.success('AI 权限已更新，下次对话和确认操作将使用新权限')
    visible.value = false
  } catch (error) {
    ElMessage.error(error.message || '保存 AI 权限失败')
  } finally {
    saving.value = false
  }
}

defineExpose({ open })
</script>

<template>
  <el-dialog v-model="visible" :title="`AI 权限 · ${role?.name || ''}`" width="min(960px, 95vw)"
             top="5vh" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving" append-to-body>
    <p class="help">先在「配置菜单」中勾选子菜单。AI 还会检查账号身份和数据归属，所有写操作都需本人确认。</p>
    <div class="controls">
      <strong>可用菜单 {{ enabled.length }} 项 · 已选权限 {{ count }} 项</strong>
      <div>
        <el-button size="small" :disabled="saving" @click="setReadOnly">全部设为只读</el-button>
        <el-button size="small" :disabled="saving" @click="clear">清空授权</el-button>
      </div>
    </div>
    <el-table :data="rows" row-key="route" max-height="54vh" stripe>
      <el-table-column label="子菜单" width="175" fixed>
        <template #default="{ row }">
          {{ row.name }}
          <el-tag v-if="!row.visible" size="small" type="info" effect="plain">未开放</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-for="(title, action) in actions" :key="action" :label="title"
                       :min-width="action === 'STATUS' ? 140 : action === 'TRANSACT' ? 110 : 78" align="center">
        <template #header>
          <el-checkbox :model-value="column(action).all" :indeterminate="column(action).partial"
                       :disabled="saving || !column(action).rows.length" :aria-label="'全选' + title"
                       @change="checked => toggleColumn(action, checked)">{{ title }}</el-checkbox>
        </template>
        <template #default="{ row }">
          <el-checkbox v-if="row.supported.includes(action)" :model-value="row.granted.includes(action)"
                       :disabled="!row.visible || saving" :aria-label="row.name + title"
                       @change="checked => toggle(row, action, checked)" />
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
    </el-table>
    <p class="help foot">勾选表头可批量设置该列。修改包含出入库、设备发放和资产消耗。删除包含停用分类和清除车牌。资金增减需单独勾选。未开放的菜单请先检查角色授权和菜单启用状态。</p>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存 AI 权限</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.help { margin: 0; color: var(--el-text-color-regular); line-height: 1.65; }
.controls { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; justify-content: space-between; margin: 14px 0; }
.foot { font-size: 13px; margin-top: 12px; }
.muted { color: var(--el-text-color-placeholder); }
</style>
