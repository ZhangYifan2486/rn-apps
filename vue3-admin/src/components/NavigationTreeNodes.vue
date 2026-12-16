<script setup>
import { ElMenuItem, ElSubMenu } from 'element-plus'

defineProps({
  nodes: {
    type: Array,
    default: () => [],
  },
})

function routeTo(path) {
  if (!path) return '/'
  return path.startsWith('/') ? path : `/${path}`
}
</script>

<template>
  <template v-for="node in nodes" :key="node.id">
    <el-sub-menu v-if="node.children?.length" :index="String(node.id)">
      <template #title>
        <span class="nav-icon">{{ node.icon || '·' }}</span>
        <span>{{ node.name }}</span>
      </template>
      <NavigationTreeNodes :nodes="node.children" />
    </el-sub-menu>
    <el-menu-item v-else :index="routeTo(node.path)">
      <span class="nav-icon">{{ node.icon || '·' }}</span>
      <span>{{ node.name }}</span>
    </el-menu-item>
  </template>
</template>
