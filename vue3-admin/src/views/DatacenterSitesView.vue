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
  ElTable,
  ElTableColumn,
} from 'element-plus'
import { datacenterApi } from '../api'
import SiteLocationPicker from '../components/SiteLocationPicker.vue'

const sites = ref([])
const servers = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogOpen = ref(false)
const locationDialogOpen = ref(false)
const editingId = ref(null)
const errorMessage = ref('')
const formRef = ref()
const form = reactive({ name: '', address: '', longitude: null, latitude: null, description: '' })
const rules = {
  name: [{ required: true, whitespace: true, message: '请输入场地名称', trigger: 'blur' }],
}
const assignedServerCount = computed(() => servers.value.length)
const hasLocation = computed(() => form.longitude != null && form.latitude != null)

async function loadData() {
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

function serverCount(siteId) {
  return servers.value.filter((server) => server.siteId === siteId).length
}

function resetForm() {
  Object.assign(form, { name: '', address: '', longitude: null, latitude: null, description: '' })
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogOpen.value = true
}

function openEdit(site) {
  editingId.value = site.id
  Object.assign(form, {
    name: site.name,
    address: site.address || '',
    longitude: site.longitude == null ? null : Number(site.longitude),
    latitude: site.latitude == null ? null : Number(site.latitude),
    description: site.description || '',
  })
  dialogOpen.value = true
}

function applyLocation(location) {
  form.longitude = location.longitude
  form.latitude = location.latitude
  if (location.address) {
    form.address = String(location.address).slice(0, 255)
  }
  ElMessage.success('已选择地图位置')
}

function clearLocation() {
  form.longitude = null
  form.latitude = null
}

function formatCoordinate(value) {
  return Number(value).toFixed(6)
}

async function saveSite() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  errorMessage.value = ''
  const payload = {
    name: form.name.trim(),
    address: form.address.trim(),
    longitude: form.longitude == null ? null : Number(form.longitude),
    latitude: form.latitude == null ? null : Number(form.latitude),
    description: form.description.trim(),
  }
  try {
    if (editingId.value) {
      await datacenterApi.updateSite(editingId.value, payload)
      ElMessage.success('场地信息已更新')
    } else {
      await datacenterApi.createSite(payload)
      ElMessage.success('场地已创建')
    }
    dialogOpen.value = false
    await loadData()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function deleteSite(site) {
  try {
    await ElMessageBox.confirm(
      serverCount(site.id)
        ? `场地“${site.name}”仍绑定 ${serverCount(site.id)} 台服务器，调整服务器场地后才能删除。`
        : `确定删除场地“${site.name}”吗？`,
      '删除场地',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await datacenterApi.deleteSite(site.id)
    ElMessage.success('场地已删除')
    await loadData()
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(loadData)
</script>

<template>
  <section class="page-stack">
    <header class="page-heading">
      <div>
        <p class="eyebrow">DATACENTER LOCATIONS</p>
        <h1>场地管理</h1>
        <p class="page-description">维护机房或部署地点，服务器可关联到对应场地。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增场地</el-button>
    </header>

    <el-alert
      v-if="errorMessage"
      :title="errorMessage"
      type="error"
      show-icon
      :closable="false"
    />

    <el-card class="surface-card" shadow="never">
      <div class="table-heading">
        <div>
          <strong>{{ sites.length }} 个场地</strong>
          <small>当前共绑定 {{ assignedServerCount }} 台服务器</small>
        </div>
      </div>
      <el-table height="100%" v-loading="loading" :data="sites" row-key="id">
        <el-table-column prop="name" label="场地名称" min-width="180" />
        <el-table-column prop="address" label="地址" min-width="220">
          <template #default="{ row }">{{ row.address || '—' }}</template>
        </el-table-column>
        <el-table-column label="地图坐标" min-width="180">
          <template #default="{ row }">
            <span v-if="row.longitude != null && row.latitude != null" class="coord-text">
              {{ formatCoordinate(row.longitude) }}, {{ formatCoordinate(row.latitude) }}
            </span>
            <span v-else class="coord-empty">未定位</span>
          </template>
        </el-table-column>
        <el-table-column label="绑定服务器" width="130">
          <template #default="{ row }">{{ serverCount(row.id) }} 台</template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="220">
          <template #default="{ row }">{{ row.description || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              :disabled="serverCount(row.id) > 0"
              @click="deleteSite(row)"
            >删除</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="暂无场地，请先新增场地" /></template>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogOpen"
      :title="editingId ? '编辑场地' : '新增场地'"
      width="min(620px, 94vw)"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="场地名称" prop="name">
          <el-input v-model="form.name" maxlength="120" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" maxlength="255" placeholder="可通过地图选点自动生成，也可手动填写" />
        </el-form-item>
        <el-form-item label="地图位置">
          <div class="location-field">
            <div class="location-coords">
              <template v-if="hasLocation">
                <span>经度 {{ formatCoordinate(form.longitude) }}</span>
                <span>纬度 {{ formatCoordinate(form.latitude) }}</span>
              </template>
              <span v-else class="location-empty">尚未选择地图位置</span>
            </div>
            <div class="location-actions">
              <el-button plain @click="locationDialogOpen = true">{{ hasLocation ? '重新选点' : '地图选点' }}</el-button>
              <el-button v-if="hasLocation" link type="danger" @click="clearLocation">清除位置</el-button>
            </div>
          </div>
          <p class="location-tip">可搜索地址或直接点击地图选点，自动生成经纬度并回填地址。</p>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSite">保存</el-button>
      </template>
    </el-dialog>

    <SiteLocationPicker
      v-model="locationDialogOpen"
      :longitude="form.longitude"
      :latitude="form.latitude"
      :address="form.address"
      @confirm="applyLocation"
    />
  </section>
</template>

<style scoped>
.page-stack { display: grid; gap: 20px; }
.page-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
.page-heading h1 { margin: 0; color: #17243b; font-size: 26px; }
.eyebrow { margin: 0 0 8px; color: #4b5fc0; font-size: 11px; font-weight: 700; letter-spacing: .14em; }
.page-description { margin: 8px 0 0; color: #5c6675; font-size: 13px; }
.surface-card { border: 1px solid #e8edf5; border-radius: 16px; }
.table-heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.table-heading > div { display: grid; gap: 4px; }
.table-heading strong { color: #34445e; font-size: 14px; }
.table-heading small { color: #5b6779; font-size: 12px; }
.coord-text { color: #3f4b61; font-family: 'Manrope', sans-serif; font-size: 12px; font-variant-numeric: tabular-nums; }
.coord-empty { color: #667085; font-size: 12px; }
.location-field { display: flex; align-items: center; justify-content: space-between; gap: 12px; width: 100%; border: 1px solid #e6ecf4; border-radius: 10px; padding: 10px 12px; background: #f8fafd; }
.location-coords { display: flex; flex-wrap: wrap; gap: 6px 16px; color: #34445e; font-size: 12px; font-variant-numeric: tabular-nums; }
.location-empty { color: #5b6779; }
.location-actions { display: flex; flex-shrink: 0; align-items: center; gap: 6px; }
.location-tip { margin: 6px 0 0; color: #5b6779; font-size: 11.5px; line-height: 1.55; }
@media (max-width: 700px) {
  .page-heading { align-items: flex-start; flex-direction: column; }
}
</style>
