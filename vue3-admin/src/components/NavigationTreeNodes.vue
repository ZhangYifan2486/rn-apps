<script setup>
import { ElMenuItem, ElSubMenu } from 'element-plus'
import { menuPath } from '../router/menuPaths.js'

defineProps({
  nodes: {
    type: Array,
    default: () => [],
  },
})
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
    <el-menu-item v-else :index="menuPath(node) || '/'">
      <span class="nav-icon">{{ node.icon || '·' }}</span>
      <span>{{ node.name }}</span>
    </el-menu-item>
  </template>
</template>
