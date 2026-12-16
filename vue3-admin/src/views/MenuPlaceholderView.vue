<script setup>
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { ElButton, ElCard, ElTag } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const auth = useAuthStore()

const currentMenu = computed(() => {
  const find = (nodes) => {
    for (const node of nodes) {
      const normalizedPath = node.path?.startsWith('/') ? node.path : `/${node.path || ''}`
      if (normalizedPath === route.path) return node
      const child = find(node.children || [])
      if (child) return child
    }
    return null
  }
  return find(auth.menus)
})
</script>

<template>
  <section class="page-section">
    <el-card shadow="never" class="panel placeholder-panel">
      <span class="placeholder-icon">{{ currentMenu?.icon || '◇' }}</span>
      <span class="eyebrow">COMING SOON</span>
      <h1>{{ currentMenu?.name || '业务页面' }}</h1>
      <p>这是已配置的导航路径 <el-tag effect="plain">{{ route.path }}</el-tag>。业务页面将在后续版本接入。</p>
      <RouterLink :to="{ name: 'dashboard' }">
        <el-button type="primary">返回工作台</el-button>
      </RouterLink>
    </el-card>
  </section>
</template>
