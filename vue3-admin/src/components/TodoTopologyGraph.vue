<script setup>
import { computed } from 'vue'
import { Background, Controls, Handle, MarkerType, Position, VueFlow } from '@xyflow/vue'
import '@xyflow/vue/style.css'

const props = defineProps({
  items: { type: Array, default: () => [] },
})

const stages = [
  { key: 'CREATED', label: '已创建' },
  { key: 'PROCESSING', label: '办理中' },
  { key: 'COMPLETED', label: '已完结' },
]
const nodeWidth = 300
const horizontalGap = 90

const trackedCount = computed(() => stages.reduce((total, stage) => (
  total + (props.items || []).filter((item) => item.status === stage.key).length
), 0))

function formatRange(startDate, endDate) {
  if (startDate && endDate) return `${startDate} ~ ${endDate}`
  if (startDate) return `${startDate} 起`
  if (endDate) return `截止 ${endDate}`
  return '未设置日期'
}

const graph = computed(() => {
  const items = props.items || []
  const grouped = new Map(stages.map((stage) => [stage.key, []]))
  for (const item of items) {
    if (grouped.has(item.status)) {
      grouped.get(item.status).push(item)
    }
  }

  const nodes = stages.map((stage, index) => {
    const rows = grouped.get(stage.key) || []
    const boundCount = rows.filter((item) => Boolean(item.taskId && item.taskName)).length
    const visibleItems = rows.slice(0, 4).map((item) => ({
      id: item.id,
      title: item.title,
      category: item.category,
      dateText: formatRange(item.startDate, item.endDate),
      taskText: item.taskName ? `${item.projectName || '未知项目'} · ${item.taskName}` : '',
    }))
    return {
      id: stage.key,
      type: 'status',
      position: { x: index * (nodeWidth + horizontalGap), y: 24 },
      data: {
        key: stage.key,
        label: stage.label,
        count: rows.length,
        boundCount,
        items: visibleItems,
        moreCount: Math.max(0, rows.length - visibleItems.length),
      },
    }
  })

  const edges = stages.slice(0, -1).map((stage, index) => ({
    id: `${stage.key}-${stages[index + 1].key}`,
    source: stage.key,
    target: stages[index + 1].key,
    type: 'smoothstep',
    markerEnd: MarkerType.ArrowClosed,
    style: { stroke: '#94a3b8', strokeWidth: 1.6 },
  }))

  return { nodes, edges }
})
</script>

<template>
  <div class="todo-topology-panel">
    <div class="todo-topology-toolbar">
      <span>共 {{ trackedCount }} 项待办 · 按状态分类展示</span>
      <small>滚轮缩放 · 拖动平移 · 使用右下角按钮适配视图</small>
    </div>
    <VueFlow
      :nodes="graph.nodes"
      :edges="graph.edges"
      :fit-view-on-init="true"
      :min-zoom="0.2"
      :max-zoom="1.5"
      :nodes-draggable="false"
      :nodes-connectable="false"
      :elements-selectable="false"
      class="todo-flow"
    >
      <template #node-status="{ data }">
        <Handle type="target" :position="Position.Left" />
        <article class="todo-stage-card" :class="`status-${data.key.toLowerCase()}`">
          <div class="todo-heading">
            <strong>{{ data.label }}</strong>
            <span class="todo-count">{{ data.count }} 项</span>
          </div>
          <div class="todo-stage-meta">已绑定事务 {{ data.boundCount }} 项</div>
          <div v-if="data.items.length" class="todo-items">
            <div v-for="item in data.items" :key="item.id" class="todo-item">
              <span class="todo-item-name" :title="item.title">{{ item.title }}</span>
              <span class="todo-item-meta">
                {{ item.category || '未分类' }} · {{ item.dateText }}
              </span>
              <span v-if="item.taskText" class="todo-item-task" :title="item.taskText">
                绑定：{{ item.taskText }}
              </span>
            </div>
            <div v-if="data.moreCount" class="todo-more">还有 {{ data.moreCount }} 项</div>
          </div>
          <div v-else class="todo-empty">暂无待办</div>
        </article>
        <Handle type="source" :position="Position.Right" />
      </template>
      <Background pattern-color="#dbe4f0" :gap="22" />
      <Controls position="bottom-right" />
    </VueFlow>
  </div>
</template>

<style>
.todo-topology-panel { display: grid; gap: 12px; }
.todo-topology-toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 20px; color: #64748b; font-size: 12px; }
.todo-topology-toolbar small { margin-left: auto; color: #94a3b8; }
.todo-flow { width: 100%; height: min(64vh, 640px); min-height: 420px; overflow: hidden; border: 1px solid #e6ecf4; border-radius: 14px; background: #f8fafc; }
.todo-flow .vue-flow__node-status { width: 300px; border: 0; border-radius: 14px; background: transparent; }
.todo-stage-card { box-sizing: border-box; min-height: 220px; border: 1px solid #dfe7f1; border-top: 3px solid #94a3b8; border-radius: 14px; padding: 14px 14px 12px; background: #fff; box-shadow: 0 8px 22px rgb(34 55 88 / 8%); }
.todo-stage-card.status-processing { border-top-color: #f59e0b; }
.todo-stage-card.status-completed { border-top-color: #10b981; }
.todo-heading { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.todo-heading strong { color: #20304c; font-size: 14px; }
.todo-count { flex: 0 0 auto; border-radius: 999px; padding: 3px 8px; color: #64748b; background: #f1f5f9; font-size: 11px; font-weight: 600; white-space: nowrap; }
.status-created .todo-count { color: #1d4ed8; background: #eff6ff; }
.status-processing .todo-count { color: #b45309; background: #fffbeb; }
.status-completed .todo-count { color: #047857; background: #ecfdf5; }
.todo-stage-meta { margin: 8px 0 10px; padding-bottom: 9px; border-bottom: 1px solid #f1f4f9; color: #7b8798; font-size: 11px; }
.todo-items { display: grid; gap: 7px; }
.todo-item { display: grid; gap: 2px; border-radius: 8px; padding: 6px 8px; background: #f8fafc; }
.todo-item-name { overflow: hidden; color: #344054; font-size: 11.5px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.todo-item-meta { overflow: hidden; color: #8592a6; font-size: 10px; text-overflow: ellipsis; white-space: nowrap; }
.todo-item-task { overflow: hidden; color: #4f6ef7; font-size: 10px; text-overflow: ellipsis; white-space: nowrap; }
.todo-more { color: #94a3b8; font-size: 10px; text-align: center; }
.todo-empty { padding: 26px 0; color: #a3adbd; font-size: 11px; text-align: center; }
.todo-flow .vue-flow__handle { width: 7px; height: 7px; border: 2px solid #fff; background: #8da1bd; box-shadow: 0 0 0 1px #8da1bd; }
.todo-flow .vue-flow__controls { overflow: hidden; border: 1px solid #e2e8f0; border-radius: 10px; box-shadow: 0 4px 14px rgb(15 23 42 / 10%); }
@media (max-width: 700px) {
  .todo-topology-toolbar small { width: 100%; margin-left: 0; }
  .todo-flow { height: 60vh; min-height: 360px; }
}
</style>
