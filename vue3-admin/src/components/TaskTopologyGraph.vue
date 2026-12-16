<script setup>
import { computed } from 'vue'
import { Background, Controls, Handle, MarkerType, Position, VueFlow } from '@xyflow/vue'
import '@xyflow/vue/style.css'

const props = defineProps({
  node: { type: Object, required: true },
  staffOptions: { type: Array, default: () => [] },
})

const statusLabels = {
  TODO: '待处理',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}
const nodeWidth = 272
const horizontalGap = 72
const verticalGap = 196

const graph = computed(() => {
  const widths = new Map()
  const nodes = []
  const edges = []

  function measure(task) {
    const children = task.children || []
    const childWidth = children.reduce((total, child) => total + measure(child), 0)
      + Math.max(0, children.length - 1) * horizontalGap
    const width = Math.max(nodeWidth, childWidth)
    widths.set(task.id, width)
    return width
  }

  function place(task, left, top) {
    const width = widths.get(task.id)
    const x = left + (width - nodeWidth) / 2
    const owner = props.staffOptions.find((staff) => staff.id === task.ownerStaffId)
    nodes.push({
      id: String(task.id),
      type: 'task',
      position: { x, y: top },
      data: {
        name: task.name,
        detail: task.detail || task.description,
        status: task.status,
        relationType: task.relationType,
        ownerName: owner?.name || '未分配负责人',
        startDate: task.startDate,
        endDate: task.endDate,
      },
    })

    const children = task.children || []
    const childrenWidth = children.reduce((total, child) => total + widths.get(child.id), 0)
      + Math.max(0, children.length - 1) * horizontalGap
    let childLeft = left + (width - childrenWidth) / 2

    for (const child of children) {
      place(child, childLeft, top + verticalGap)
      edges.push({
        id: `${task.id}-${child.id}`,
        source: String(task.id),
        target: String(child.id),
        type: 'smoothstep',
        label: child.relationType === 'BRANCH' ? '分支' : '子事务',
        markerEnd: MarkerType.ArrowClosed,
        style: { stroke: child.relationType === 'BRANCH' ? '#8b5cf6' : '#9aabc2', strokeWidth: 1.5 },
        labelStyle: { fill: '#64748b', fontSize: 11 },
        labelBgStyle: { fill: '#f8fafc', fillOpacity: 0.95 },
      })
      childLeft += widths.get(child.id) + horizontalGap
    }
  }

  const width = measure(props.node)
  place(props.node, 0, 24)
  return { nodes, edges, width }
})

const nodeCount = computed(() => graph.value.nodes.length)

function dateRange(data) {
  if (!data.startDate && !data.endDate) return '未设置日期'
  return `${data.startDate || '未开始'} — ${data.endDate || '未结束'}`
}
</script>

<template>
  <div class="topology-panel">
    <div class="topology-toolbar">
      <span>{{ nodeCount }} 个事务节点</span>
      <div class="topology-legend">
        <span><i class="legend-dot status-todo"></i>待处理</span>
        <span><i class="legend-dot status-in-progress"></i>进行中</span>
        <span><i class="legend-dot status-completed"></i>已完成</span>
        <span><i class="legend-dot status-cancelled"></i>已取消</span>
      </div>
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
      class="task-flow"
    >
      <template #node-task="{ data }">
        <Handle type="target" :position="Position.Top" />
        <article class="task-node-card" :class="`status-${data.status?.toLowerCase()}`">
          <div class="node-heading">
            <strong :title="data.name">{{ data.name }}</strong>
            <span class="node-status">{{ statusLabels[data.status] || data.status }}</span>
          </div>
          <p v-if="data.detail" class="node-detail" :title="data.detail">{{ data.detail }}</p>
          <div class="node-meta">
            <span>{{ data.ownerName }}</span>
            <span>{{ dateRange(data) }}</span>
          </div>
          <span class="node-kind">
            {{ data.relationType === 'BRANCH' ? '分支事务' : '事务' }}
          </span>
        </article>
        <Handle type="source" :position="Position.Bottom" />
      </template>
      <Background pattern-color="#dbe4f0" :gap="22" />
      <Controls position="bottom-right" />
    </VueFlow>
  </div>
</template>

<style>
.topology-panel { display: grid; gap: 12px; }
.topology-toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 20px; color: #64748b; font-size: 12px; }
.topology-legend { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.topology-legend span { display: inline-flex; align-items: center; gap: 5px; }
.topology-legend .legend-dot { width: 8px; height: 8px; border-radius: 50%; }
.legend-dot.status-todo { background: #94a3b8; }
.legend-dot.status-in-progress { background: #3b82f6; }
.legend-dot.status-completed { background: #10b981; }
.legend-dot.status-cancelled { background: #cbd5e1; }
.topology-toolbar small { margin-left: auto; color: #94a3b8; }
.task-flow { width: 100%; height: min(68vh, 760px); min-height: 430px; overflow: hidden; border: 1px solid #e6ecf4; border-radius: 14px; background: #f8fafc; }
.task-flow .vue-flow__node-task { width: 272px; border: 0; border-radius: 14px; background: transparent; }
.task-node-card { position: relative; min-height: 116px; box-sizing: border-box; border: 1px solid #dfe7f1; border-top: 3px solid #94a3b8; border-radius: 14px; padding: 13px 14px 12px; background: #fff; box-shadow: 0 8px 22px rgb(34 55 88 / 8%); }
.task-node-card.status-in_progress { border-top-color: #3b82f6; }
.task-node-card.status-completed { border-top-color: #10b981; }
.task-node-card.status-cancelled { border-top-color: #cbd5e1; }
.node-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.node-heading strong { display: -webkit-box; overflow: hidden; color: #20304c; font-size: 13px; line-height: 1.5; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.node-status { flex: 0 0 auto; border-radius: 999px; padding: 3px 7px; color: #64748b; background: #f1f5f9; font-size: 10px; white-space: nowrap; }
.status-in_progress .node-status { color: #1d4ed8; background: #eff6ff; }
.status-completed .node-status { color: #047857; background: #ecfdf5; }
.status-cancelled .node-status { color: #64748b; background: #f1f5f9; }
.node-detail { display: -webkit-box; overflow: hidden; margin: 9px 0 7px; color: #64748b; font-size: 11px; line-height: 1.45; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.node-meta { display: flex; flex-direction: column; gap: 3px; margin-top: 10px; color: #8592a6; font-size: 10px; }
.node-kind { position: absolute; right: 12px; bottom: 11px; color: #94a3b8; font-size: 9px; }
.task-flow .vue-flow__handle { width: 7px; height: 7px; border: 2px solid #fff; background: #8da1bd; box-shadow: 0 0 0 1px #8da1bd; }
.task-flow .vue-flow__controls { overflow: hidden; border: 1px solid #e2e8f0; border-radius: 10px; box-shadow: 0 4px 14px rgb(15 23 42 / 10%); }
@media (max-width: 700px) {
  .topology-toolbar small { width: 100%; margin-left: 0; }
  .task-flow { height: 62vh; min-height: 360px; }
}
</style>
