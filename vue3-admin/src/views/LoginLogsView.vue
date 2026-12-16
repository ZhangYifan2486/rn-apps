<script setup>
import { onMounted, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElEmpty,
  ElInput,
  ElPagination,
  ElTable,
  ElTableColumn,
} from 'element-plus'
import { loginLogApi } from '../api'

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const searchUsername = ref('')
const loading = ref(false)
const errorMessage = ref('')

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await loginLogApi.page({
      current: page,
      size: pageSize,
      username: searchUsername.value.trim() || undefined,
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

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">AUTHENTICATION HISTORY</span>
        <h1>登录日志</h1>
        <p>查看管理员和职员的成功登录记录。</p>
      </div>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>日志总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>记录内容</span><strong>用户名与登录时间</strong></el-card>
    </div>

    <el-card shadow="never" class="panel login-log-table-card">
      <div class="panel-toolbar">
        <div>
          <h2>登录记录</h2>
          <p>日志表不记录来源 IP、设备信息或失败登录。</p>
        </div>
        <div class="inline-search">
          <el-input
            v-model="searchUsername"
            clearable
            placeholder="按用户名筛选"
            @keyup.enter="loadPage(1)"
          />
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
          <el-button plain :loading="loading" @click="loadPage()">刷新</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="login-log-alert"
      />

      <div class="login-log-table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="日志 ID" width="100" />
          <el-table-column prop="username" label="登录用户" min-width="180">
            <template #default="{ row }">{{ row.username || '—' }}</template>
          </el-table-column>
          <el-table-column label="登录时间" min-width="220">
            <template #default="{ row }">{{ formatDateTime(row.loginTime) }}</template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无登录记录" />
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
  </section>
</template>
