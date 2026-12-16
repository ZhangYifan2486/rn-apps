<script setup>
import { ElMenu } from 'element-plus'
import { useRoute } from 'vue-router'
import NavigationTreeNodes from './NavigationTreeNodes.vue'

defineProps({
  nodes: {
    type: Array,
    default: () => [],
  },
})

const route = useRoute()
</script>

<template>
  <el-menu
    :default-active="route.path"
    :unique-opened="true"
    router
    class="dynamic-nav element-navigation"
  >
    <NavigationTreeNodes :nodes="nodes" />
  </el-menu>
</template>
