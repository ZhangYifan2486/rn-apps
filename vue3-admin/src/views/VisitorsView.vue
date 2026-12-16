<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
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
} from 'element-plus'
import { visitorApi } from '../api'

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchName = ref('')
const searchPhone = ref('')
const searchOpenid = ref('')
const loading = ref(false)
const saving = ref(false)
const detailLoading = ref(false)
const detailOpen = ref(false)
const editOpen = ref(false)
const showSensitive = ref(false)
const detail = ref(null)
const errorMessage = ref('')
const formRef = ref()
const form = reactive({
  id: null,
  openid: '',
  name: '',
  phone: '',
  idNumber: '',
  company: '',
  door: '',
  remark: '',
})

const currentPageCarCount = computed(() => records.value.filter((visitor) => visitor.car).length)

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await visitorApi.page({
      current: page,
      size: pageSize,
      name: searchName.value.trim() || undefined,
      phone: searchPhone.value.trim() || undefined,
      openid: searchOpenid.value.trim() || undefined,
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

function maskPhone(value) {
  if (!value) return '—'
  return value.length > 7 ? `${value.slice(0, 3)}****${value.slice(-4)}` : value
}

function maskIdNumber(value) {
  if (!value) return '—'
  return value.length > 8 ? `${value.slice(0, 4)}**********${value.slice(-4)}` : value
}

function maskOpenid(value) {
  if (!value) return '—'
  return value.length > 10 ? `${value.slice(0, 4)}…${value.slice(-4)}` : `${value.slice(0, 3)}…`
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

async function openDetail(row) {
  detailLoading.value = true
  detail.value = null
  showSensitive.value = false
  detailOpen.value = true
  errorMessage.value = ''
  try {
    detail.value = await visitorApi.get(row.id)
  } catch (error) {
    errorMessage.value = error.message
    detailOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

function openEdit(visitor) {
  Object.assign(form, {
    id: visitor.id,
    openid: visitor.openid || '',
    name: visitor.name || '',
    phone: visitor.phone || '',
    idNumber: visitor.idNumber || '',
    company: visitor.company || '',
    door: visitor.door || '',
    remark: visitor.remark || '',
  })
  errorMessage.value = ''
  editOpen.value = true
}

async function saveVisitor() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  errorMessage.value = ''
  try {
    await visitorApi.update(form.id, {
      openid: form.openid,
      name: form.name.trim(),
      phone: form.phone.trim(),
      idNumber: form.idNumber.trim(),
      company: form.company.trim(),
      door: form.door.trim(),
      remark: form.remark.trim(),
    })
    ElMessage.success('访客资料已更新')
    editOpen.value = false
    await loadPage(current.value)
    if (detail.value?.id === form.id) {
      detail.value = await visitorApi.get(form.id)
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    saving.value = false
  }
}

async function clearCar(visitor) {
  try {
    await ElMessageBox.confirm(
      `确定清除访客“${visitor.name || visitor.id}”当前登记的车牌吗？历史申请单不会更改。`,
      '清除访客车牌',
      {
        confirmButtonText: '清除车牌',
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
    await visitorApi.clearCar(visitor.id)
    ElMessage.success('访客车牌已清除')
    await loadPage(current.value)
    if (detail.value?.id === visitor.id) {
      detail.value = await visitorApi.get(visitor.id)
    }
  } catch (error) {
    errorMessage.value = error.message
  }
}

const formRules = {
  name: [{ max: 255, message: '姓名不能超过 255 个字符', trigger: 'blur' }],
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">WECHAT VISITORS</span>
        <h1>访客管理</h1>
        <p>查看微信小程序登录用户资料；敏感信息在列表中默认脱敏。</p>
      </div>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>访客总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页访客</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>已登记车牌</span><strong>{{ currentPageCarCount }}</strong></el-card>
    </div>

    <el-card shadow="never" class="panel visitor-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>微信访客名册</h2>
          <p>访客记录由小程序登录创建；车牌仅能通过申请审批生效或在此清除。</p>
        </div>
        <div class="inline-search visitor-search">
          <el-input v-model="searchName" clearable placeholder="访客姓名" @keyup.enter="loadPage(1)" />
          <el-input v-model="searchPhone" clearable placeholder="手机号" @keyup.enter="loadPage(1)" />
          <el-input v-model="searchOpenid" clearable placeholder="微信 OpenID" @keyup.enter="loadPage(1)" />
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="visitor-alert"
      />

      <div class="visitor-table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="访客 ID" width="90" />
          <el-table-column prop="name" label="姓名" min-width="120">
            <template #default="{ row }">{{ row.name || '未完善' }}</template>
          </el-table-column>
          <el-table-column label="手机号" min-width="130">
            <template #default="{ row }">{{ maskPhone(row.phone) }}</template>
          </el-table-column>
          <el-table-column prop="company" label="所属单位" min-width="150">
            <template #default="{ row }">{{ row.company || '—' }}</template>
          </el-table-column>
          <el-table-column prop="car" label="当前车牌" min-width="120">
            <template #default="{ row }">{{ row.car || '—' }}</template>
          </el-table-column>
          <el-table-column label="微信 OpenID" min-width="140">
            <template #default="{ row }">{{ maskOpenid(row.openid) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button link type="primary" @click="openEdit(row)">编辑资料</el-button>
              <el-button v-if="row.car" link type="danger" @click="clearCar(row)">清除车牌</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无微信访客记录" />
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

    <el-dialog v-model="detailOpen" width="760px" destroy-on-close>
      <template #header>
        <div class="visitor-dialog-header">
          <span>访客详情</span>
          <el-button link type="primary" @click="showSensitive = !showSensitive">
            {{ showSensitive ? '隐藏敏感信息' : '显示敏感信息' }}
          </el-button>
        </div>
      </template>
      <el-empty v-if="detailLoading" description="正在加载访客资料..." />
      <el-descriptions v-else-if="detail" :column="2" border>
        <el-descriptions-item label="访客 ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="来源">微信小程序</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.name || '未完善' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">
          {{ showSensitive ? (detail.phone || '—') : maskPhone(detail.phone) }}
        </el-descriptions-item>
        <el-descriptions-item label="身份证号">
          {{ showSensitive ? (detail.idNumber || '—') : maskIdNumber(detail.idNumber) }}
        </el-descriptions-item>
        <el-descriptions-item label="所属单位">{{ detail.company || '—' }}</el-descriptions-item>
        <el-descriptions-item label="门岗/来访信息">{{ detail.door || '—' }}</el-descriptions-item>
        <el-descriptions-item label="当前车牌">{{ detail.car || '—' }}</el-descriptions-item>
        <el-descriptions-item label="来访开始">{{ formatDateTime(detail.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="来访结束">{{ formatDateTime(detail.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="微信 OpenID" :span="2">
          {{ showSensitive ? (detail.openid || '—') : maskOpenid(detail.openid) }}
        </el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailOpen = false">关闭</el-button>
        <el-button v-if="detail?.car" type="danger" plain @click="clearCar(detail)">清除车牌</el-button>
        <el-button v-if="detail" type="primary" @click="openEdit(detail)">编辑资料</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editOpen" title="编辑访客资料" width="680px" destroy-on-close>
      <el-alert
        title="OpenID 不可修改；留空字段会保留原值。车牌仅能通过申请审批更新。"
        type="info"
        :closable="false"
        class="visitor-edit-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="visitor-form-grid">
          <el-form-item label="姓名" prop="name">
            <el-input v-model="form.name" maxlength="255" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="form.phone" maxlength="255" />
          </el-form-item>
          <el-form-item label="身份证号">
            <el-input v-model="form.idNumber" maxlength="20" />
          </el-form-item>
          <el-form-item label="所属单位">
            <el-input v-model="form.company" maxlength="255" />
          </el-form-item>
          <el-form-item label="门岗/来访信息">
            <el-input v-model="form.door" maxlength="255" />
          </el-form-item>
          <el-form-item label="OpenID">
            <el-input :model-value="maskOpenid(form.openid)" disabled />
          </el-form-item>
          <el-form-item label="备注" class="visitor-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveVisitor">保存资料</el-button>
      </template>
    </el-dialog>
  </section>
</template>
