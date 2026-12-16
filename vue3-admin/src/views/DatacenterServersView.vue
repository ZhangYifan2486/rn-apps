<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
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
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { datacenterApi } from '../api'
import DatacenterServerServices from '../components/DatacenterServerServices.vue'

const servers = ref([])
const sites = ref([])
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const viewMode = ref('table')
const expandedServerId = ref(null)
const serverDialogOpen = ref(false)
const serviceDialogOpen = ref(false)
const editingServerId = ref(null)
const editingServiceId = ref(null)
const activeServer = ref(null)
const serverFormRef = ref()
const serviceFormRef = ref()
let refreshTimer

const serverForm = reactive({
  name: '',
  ipAddress: '',
  networkType: 'INTERNAL',
  siteId: null,
  description: '',
})
const serviceForm = reactive({
  name: '',
  port: null,
  description: '',
  sortOrder: 0,
})
const serverRules = {
  name: [{ required: true, whitespace: true, message: '请输入服务器名称', trigger: 'blur' }],
  ipAddress: [{ required: true, whitespace: true, message: '请输入服务器 IP 地址', trigger: 'blur' }],
  networkType: [{ required: true, message: '请选择网络类型', trigger: 'change' }],
}
const serviceRules = {
  name: [{ required: true, whitespace: true, message: '请输入服务名称', trigger: 'blur' }],
  port: [
    { required: true, message: '请输入端口号', trigger: 'blur' },
    { type: 'number', min: 1, max: 65535, message: '端口范围为 1 至 65535', trigger: 'blur' },
  ],
}

async function loadServers(showLoading = false) {
  if (showLoading) loading.value = true
  try {
    servers.value = await datacenterApi.servers()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    if (showLoading) loading.value = false
  }
}

async function loadSites() {
  try {
    sites.value = await datacenterApi.sites()
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadInitial() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [siteRows, serverRows] = await Promise.all([
      datacenterApi.sites(),
      datacenterApi.servers(),
    ])
    sites.value = siteRows
    servers.value = serverRows
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetServerForm() {
  Object.assign(serverForm, {
    name: '',
    ipAddress: '',
    networkType: 'INTERNAL',
    siteId: null,
    description: '',
  })
}

function openCreateServer() {
  editingServerId.value = null
  resetServerForm()
  serverDialogOpen.value = true
}

function openEditServer(server) {
  editingServerId.value = server.id
  Object.assign(serverForm, {
    name: server.name,
    ipAddress: server.ipAddress,
    networkType: server.networkType,
    siteId: server.siteId,
    description: server.description || '',
  })
  serverDialogOpen.value = true
}

async function saveServer() {
  if (!serverFormRef.value) return
  try {
    await serverFormRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  errorMessage.value = ''
  const payload = {
    ...serverForm,
    name: serverForm.name.trim(),
    ipAddress: serverForm.ipAddress.trim(),
    siteId: serverForm.siteId || null,
    description: serverForm.description.trim(),
  }
  try {
    if (editingServerId.value) {
      await datacenterApi.updateServer(editingServerId.value, payload)
      ElMessage.success('服务器已更新')
    } else {
      await datacenterApi.createServer(payload)
      ElMessage.success('服务器已添加')
    }
    serverDialogOpen.value = false
    await Promise.all([loadServers(), loadSites()])
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function deleteServer(server) {
  try {
    await ElMessageBox.confirm(
      `删除服务器“${server.name}”会同时删除其服务配置，确定继续吗？`,
      '删除服务器',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await datacenterApi.deleteServer(server.id)
    ElMessage.success('服务器已删除')
    await Promise.all([loadServers(), loadSites()])
  } catch (error) {
    errorMessage.value = error.message
  }
}

function openCreateService(server) {
  activeServer.value = server
  editingServiceId.value = null
  Object.assign(serviceForm, { name: '', port: null, description: '', sortOrder: 0 })
  serviceDialogOpen.value = true
}

function openEditService(server, service) {
  activeServer.value = server
  editingServiceId.value = service.id
  Object.assign(serviceForm, {
    name: service.name,
    port: service.port,
    description: service.description || '',
    sortOrder: service.sortOrder || 0,
  })
  serviceDialogOpen.value = true
}

async function saveService() {
  if (!serviceFormRef.value) return
  try {
    await serviceFormRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  const payload = {
    ...serviceForm,
    name: serviceForm.name.trim(),
    port: Number(serviceForm.port),
    description: serviceForm.description.trim(),
  }
  try {
    if (editingServiceId.value) {
      await datacenterApi.updateService(activeServer.value.id, editingServiceId.value, payload)
      ElMessage.success('服务配置已更新')
    } else {
      await datacenterApi.createService(activeServer.value.id, payload)
      ElMessage.success('服务已添加')
    }
    serviceDialogOpen.value = false
    await loadServers()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function deleteService(server, service) {
  try {
    await ElMessageBox.confirm(`确定删除服务“${service.name}”吗？`, '删除服务', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await datacenterApi.deleteService(server.id, service.id)
    ElMessage.success('服务已删除')
    await loadServers()
  } catch (error) {
    errorMessage.value = error.message
  }
}

function toggleExpanded(serverId) {
  expandedServerId.value = expandedServerId.value === serverId ? null : serverId
}

function statusLabel(status) {
  if (status === 'UP') return '在线'
  if (status === 'DOWN') return '离线'
  return '检测中'
}

function statusType(status) {
  if (status === 'UP') return 'success'
  if (status === 'DOWN') return 'danger'
  return 'info'
}

function networkTypeLabel(networkType) {
  return networkType === 'PUBLIC' ? '公网' : '内网'
}

function networkTypeTag(networkType) {
  return networkType === 'PUBLIC' ? 'warning' : 'success'
}

function formatProbeTime(value) {
  if (!value) return '尚未检测'
  return new Date(value).toLocaleString()
}

onMounted(() => {
  loadInitial()
  refreshTimer = window.setInterval(() => loadServers(), 15000)
})

onBeforeUnmount(() => {
  window.clearInterval(refreshTimer)
})
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">DATACENTER INVENTORY</p>
        <h1>服务器管理</h1>
        <p class="page-description">服务器在线状态定时检测；服务状态仅检测已登记的 TCP 端口。</p>
      </div>
      <el-button type="primary" @click="openCreateServer">新增服务器</el-button>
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
        <div>
          <strong>{{ servers.length }} 台服务器</strong>
          <small>状态约每 30 秒检测一次</small>
        </div>
        <el-radio-group v-model="viewMode" size="small">
          <el-radio-button value="table">列表</el-radio-button>
          <el-radio-button value="grid">网格</el-radio-button>
        </el-radio-group>
      </div>

      <el-table height="100%" v-if="viewMode === 'table'" v-loading="loading" :data="servers" row-key="id">
        <el-table-column type="expand" width="48">
          <template #default="{ row }">
            <DatacenterServerServices
              :server="row"
              @add="openCreateService"
              @edit="openEditService"
              @delete="deleteService"
            />
          </template>
        </el-table-column>
        <el-table-column prop="name" label="服务器" min-width="170" />
        <el-table-column prop="ipAddress" label="IP 地址" min-width="150" />
        <el-table-column label="网络类型" width="100">
          <template #default="{ row }">
            <el-tag :type="networkTypeTag(row.networkType)" effect="plain">
              {{ networkTypeLabel(row.networkType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="场地" min-width="130">
          <template #default="{ row }">{{ row.siteName || '未分配' }}</template>
        </el-table-column>
        <el-table-column label="主机状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.pingStatus)" effect="light">{{ statusLabel(row.pingStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="延迟 / 检测时间" min-width="200">
          <template #default="{ row }">
            {{ row.pingLatencyMs == null ? '—' : `${row.pingLatencyMs} ms` }}
            <small class="probe-time">{{ formatProbeTime(row.lastPingAt) }}</small>
          </template>
        </el-table-column>
        <el-table-column label="服务" width="90">
          <template #default="{ row }">{{ row.services?.length || 0 }} 项</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEditServer(row)">编辑</el-button>
            <el-button link type="danger" @click="deleteServer(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="暂无服务器，请先新增服务器" /></template>
      </el-table>

      <div v-else-if="!servers.length && !loading" class="empty-grid">
        <el-empty description="暂无服务器，请先新增服务器" />
      </div>
      <div v-else class="server-grid" v-loading="loading">
        <el-card
          v-for="server in servers"
          :key="server.id"
          class="server-card"
          :class="{ 'is-expanded': expandedServerId === server.id }"
          shadow="hover"
          @click="toggleExpanded(server.id)"
        >
          <div class="server-card-heading">
            <div>
              <strong>{{ server.name }}</strong>
              <span>{{ server.ipAddress }}</span>
            </div>
            <el-tag :type="statusType(server.pingStatus)">{{ statusLabel(server.pingStatus) }}</el-tag>
          </div>
          <div class="server-card-meta">
            <el-tag size="small" :type="networkTypeTag(server.networkType)" effect="plain">
              {{ networkTypeLabel(server.networkType) }}
            </el-tag>
            <span>{{ server.siteName || '未分配场地' }}</span>
            <span>{{ server.services?.length || 0 }} 项服务</span>
          </div>
          <div class="server-card-footer">
            <small>{{ formatProbeTime(server.lastPingAt) }}</small>
            <div @click.stop>
              <el-button link type="primary" @click="openEditServer(server)">编辑</el-button>
              <el-button link type="danger" @click="deleteServer(server)">删除</el-button>
            </div>
          </div>
          <div v-if="expandedServerId === server.id" class="server-expanded" @click.stop>
            <DatacenterServerServices
              :server="server"
              @add="openCreateService"
              @edit="openEditService"
              @delete="deleteService"
            />
          </div>
        </el-card>
      </div>
    </el-card>

    <el-dialog
      v-model="serverDialogOpen"
      :title="editingServerId ? '编辑服务器' : '新增服务器'"
      width="min(620px, 94vw)"
      destroy-on-close
    >
      <el-form ref="serverFormRef" :model="serverForm" :rules="serverRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="服务器名称" prop="name">
            <el-input v-model="serverForm.name" maxlength="150" />
          </el-form-item>
          <el-form-item label="IP 地址" prop="ipAddress">
            <el-input v-model="serverForm.ipAddress" maxlength="45" placeholder="IPv4 或 IPv6 地址" />
          </el-form-item>
          <el-form-item label="网络类型" prop="networkType">
            <el-select v-model="serverForm.networkType">
              <el-option label="内网服务器" value="INTERNAL" />
              <el-option label="公网服务器" value="PUBLIC" />
            </el-select>
          </el-form-item>
          <el-form-item label="所属场地">
            <el-select v-model="serverForm.siteId" clearable placeholder="可暂不分配">
              <el-option v-for="site in sites" :key="site.id" :label="site.name" :value="site.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="服务器说明" class="form-wide">
            <el-input v-model="serverForm.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="serverDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveServer">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="serviceDialogOpen"
      :title="editingServiceId ? '编辑服务' : '添加服务'"
      width="min(560px, 94vw)"
      destroy-on-close
    >
      <el-form ref="serviceFormRef" :model="serviceForm" :rules="serviceRules" label-position="top">
        <el-form-item label="服务名称" prop="name">
          <el-input v-model="serviceForm.name" maxlength="120" placeholder="例如：Nginx、MySQL" />
        </el-form-item>
        <el-form-item label="TCP 端口" prop="port">
          <el-input v-model.number="serviceForm.port" type="number" min="1" max="65535" />
        </el-form-item>
        <el-form-item label="服务说明">
          <el-input v-model="serviceForm.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="serviceDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveService">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.page-stack { display: grid; gap: 20px; }
.page-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
.page-heading h1 { margin: 0; color: #17243b; font-size: 26px; }
.eyebrow { margin: 0 0 8px; color: #4b5fc0; font-size: 11px; font-weight: 700; letter-spacing: .14em; }
.page-description { margin: 8px 0 0; color: #5c6675; font-size: 13px; letter-spacing: .01em; }
.surface-card { border: 1px solid #e8edf5; border-radius: 16px; }
.toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 16px; }
.toolbar > div:first-child { display: grid; gap: 4px; }
.toolbar strong { color: #34445e; font-size: 14px; }
.toolbar small, .probe-time { display: block; color: #5b6779; font-size: 12px; line-height: 1.45; }
.server-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 16px; }
.server-card { cursor: pointer; border: 1px solid #e7edf5; border-radius: 14px; transition: border-color .16s ease, box-shadow .16s ease; }
.server-card:hover, .server-card.is-expanded { border-color: #b7c8e3; }
.server-card-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.server-card-heading > div { display: grid; gap: 6px; min-width: 0; }
.server-card-heading strong { overflow: hidden; color: #253650; font-size: 15px; text-overflow: ellipsis; white-space: nowrap; }
.server-card-heading span { color: #5b6779; font-size: 12px; }
.server-card-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-top: 16px; color: #475467; font-size: 11.5px; }
.server-card-footer { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 14px; }
.server-card-footer small { color: #5b6779; font-size: 11.5px; line-height: 1.45; }
.server-expanded { margin-top: 14px; cursor: default; }
.empty-grid { min-height: 260px; display: grid; place-items: center; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.form-grid .el-select { width: 100%; }
.form-wide { grid-column: 1 / -1; }
@media (max-width: 700px) {
  .page-heading { align-items: flex-start; flex-direction: column; }
  .form-grid { grid-template-columns: 1fr; }
  .form-wide { grid-column: auto; }
}
</style>
