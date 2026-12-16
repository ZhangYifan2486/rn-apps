<script setup>
import { ElButton, ElEmpty, ElTag } from 'element-plus'

defineProps({
  server: { type: Object, required: true },
})

defineEmits(['add', 'edit', 'delete'])

const statusLabels = { UP: '运行中', DOWN: '未响应', UNKNOWN: '检测中' }

function statusType(status) {
  if (status === 'UP') return 'success'
  if (status === 'DOWN') return 'danger'
  return 'info'
}

function latencyLabel(latencyMs) {
  return latencyMs == null ? '' : `${latencyMs} ms`
}
</script>

<template>
  <section class="service-panel">
    <header class="service-panel-header">
      <div>
        <strong>已登记服务</strong>
        <span>仅检测配置的 TCP 端口，不自动扫描主机进程</span>
      </div>
      <el-button size="small" type="primary" plain @click="$emit('add', server)">添加服务</el-button>
    </header>

    <el-empty v-if="!server.services?.length" description="尚未登记服务端口" :image-size="56" />
    <div v-else class="service-list">
      <article v-for="service in server.services" :key="service.id" class="service-item">
        <div class="service-main">
          <strong>{{ service.name }}</strong>
          <el-tag size="small" effect="plain">TCP : {{ service.port }}</el-tag>
          <el-tag size="small" :type="statusType(service.status)">
            {{ statusLabels[service.status] || '检测中' }}
          </el-tag>
          <small v-if="service.latencyMs != null">{{ latencyLabel(service.latencyMs) }}</small>
        </div>
        <p v-if="service.description">{{ service.description }}</p>
        <div class="service-actions">
          <el-button link type="primary" @click="$emit('edit', server, service)">编辑</el-button>
          <el-button link type="danger" @click="$emit('delete', server, service)">删除</el-button>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.service-panel { display: grid; gap: 12px; padding: 16px; border: 1px solid #e8edf5; border-radius: 12px; background: #fbfcfe; }
.service-panel-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.service-panel-header > div { display: grid; gap: 4px; }
.service-panel-header strong { color: #23334e; font-size: 13px; }
.service-panel-header span { color: #8a96a9; font-size: 11px; }
.service-list { display: grid; gap: 8px; }
.service-item { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 4px 12px; border: 1px solid #e7edf5; border-radius: 10px; padding: 10px 12px; background: #fff; }
.service-main { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.service-main strong { color: #34445e; font-size: 12px; }
.service-main small { color: #8491a4; font-size: 11px; }
.service-item p { grid-column: 1; margin: 0; color: #7d899b; font-size: 11px; }
.service-actions { grid-column: 2; grid-row: 1 / span 2; white-space: nowrap; }
@media (max-width: 600px) {
  .service-item { grid-template-columns: 1fr; }
  .service-actions { grid-column: 1; grid-row: auto; }
}
</style>
