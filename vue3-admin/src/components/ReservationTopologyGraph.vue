<script setup>
import { computed } from 'vue'
import { Background, Controls, Handle, MarkerType, Position, VueFlow } from '@xyflow/vue'
import '@xyflow/vue/style.css'

const props = defineProps({
  items: { type: Array, default: () => [] },
})

const stages = [
  { key: 'UNPUBLISHED', label: '未发布' },
  { key: 'RESERVING', label: '预定中' },
  { key: 'PRODUCING', label: '制作中' },
  { key: 'FINAL_PAYMENT', label: '结尾款' },
  { key: 'COMPLETED', label: '完结' },
]
const nodeWidth = 250
const horizontalGap = 76

const trackedCount = computed(() => stages.reduce((total, stage) => (
  total + (props.items || []).filter((item) => item.status === stage.key).length
), 0))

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
    const totalAmount = rows.reduce((sum, item) => sum + Number(item.totalAmount || 0), 0)
    const visibleItems = rows.slice(0, 4).map((item) => ({
      id: item.id,
      name: item.name,
      customer: item.customer,
      totalAmount: item.totalAmount,
    }))
    return {
      id: stage.key,
      type: 'status',
      position: { x: index * (nodeWidth + horizontalGap), y: 24 },
      data: {
        key: stage.key,
        label: stage.label,
        count: rows.length,
        totalAmount,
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

function formatMoney(value) {
  if (value == null) return '—'
  return `¥${new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Number(value || 0))}`
}
</script>

<template>
  <div class="reservation-topology-panel">
    <div class="reservation-topology-toolbar">
      <span>共 {{ trackedCount }} 项预定 · 按状态追踪展示</span>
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
      class="reservation-flow"
    >
      <template #node-status="{ data }">
        <Handle type="target" :position="Position.Left" />
        <article class="reservation-stage-card" :class="`status-${data.key.toLowerCase()}`">
          <div class="res-heading">
            <strong>{{ data.label }}</strong>
            <span class="res-count">{{ data.count }} 项</span>
          </div>
          <div class="res-amount">总金额 {{ formatMoney(data.totalAmount) }}</div>
          <div v-if="data.items.length" class="res-items">
            <div v-for="item in data.items" :key="item.id" class="res-item">
              <span class="res-item-name" :title="item.name">{{ item.name }}</span>
              <span class="res-item-meta">
                {{ item.customer || '未填写客户' }} · {{ formatMoney(item.totalAmount) }}
              </span>
            </div>
            <div v-if="data.moreCount" class="res-more">还有 {{ data.moreCount }} 项</div>
          </div>
          <div v-else class="res-empty">暂无预定项</div>
        </article>
        <Handle type="source" :position="Position.Right" />
      </template>
      <Background pattern-color="#dbe4f0" :gap="22" />
      <Controls position="bottom-right" />
    </VueFlow>
  </div>
</template>

<style>
.reservation-topology-panel { display: grid; gap: 12px; }
.reservation-topology-toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 20px; color: #64748b; font-size: 12px; }
.reservation-topology-toolbar small { margin-left: auto; color: #94a3b8; }
.reservation-flow { width: 100%; height: min(66vh, 680px); min-height: 420px; overflow: hidden; border: 1px solid #e6ecf4; border-radius: 14px; background: #f8fafc; }
.reservation-flow .vue-flow__node-status { width: 250px; border: 0; border-radius: 14px; background: transparent; }
.reservation-stage-card { box-sizing: border-box; min-height: 210px; border: 1px solid #dfe7f1; border-top: 3px solid #94a3b8; border-radius: 14px; padding: 14px 14px 12px; background: #fff; box-shadow: 0 8px 22px rgb(34 55 88 / 8%); }
.reservation-stage-card.status-reserving { border-top-color: #f59e0b; }
.reservation-stage-card.status-producing { border-top-color: #3b82f6; }
.reservation-stage-card.status-final_payment { border-top-color: #ef4444; }
.reservation-stage-card.status-completed { border-top-color: #10b981; }
.res-heading { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.res-heading strong { color: #20304c; font-size: 14px; }
.res-count { flex: 0 0 auto; border-radius: 999px; padding: 3px 8px; color: #64748b; background: #f1f5f9; font-size: 11px; font-weight: 600; white-space: nowrap; }
.status-unpublished .res-count { color: #64748b; background: #f1f5f9; }
.status-reserving .res-count { color: #b45309; background: #fffbeb; }
.status-producing .res-count { color: #1d4ed8; background: #eff6ff; }
.status-final_payment .res-count { color: #b91c1c; background: #fef2f2; }
.status-completed .res-count { color: #047857; background: #ecfdf5; }
.res-amount { margin: 8px 0 10px; padding-bottom: 9px; border-bottom: 1px solid #f1f4f9; color: #7b8798; font-size: 11px; }
.res-items { display: grid; gap: 7px; }
.res-item { display: grid; gap: 2px; border-radius: 8px; padding: 6px 8px; background: #f8fafc; }
.res-item-name { overflow: hidden; color: #344054; font-size: 11.5px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.res-item-meta { overflow: hidden; color: #8592a6; font-size: 10px; text-overflow: ellipsis; white-space: nowrap; }
.res-more { color: #94a3b8; font-size: 10px; text-align: center; }
.res-empty { padding: 26px 0; color: #a3adbd; font-size: 11px; text-align: center; }
.reservation-flow .vue-flow__handle { width: 7px; height: 7px; border: 2px solid #fff; background: #8da1bd; box-shadow: 0 0 0 1px #8da1bd; }
.reservation-flow .vue-flow__controls { overflow: hidden; border: 1px solid #e2e8f0; border-radius: 10px; box-shadow: 0 4px 14px rgb(15 23 42 / 10%); }
@media (max-width: 700px) {
  .reservation-topology-toolbar small { width: 100%; margin-left: 0; }
  .reservation-flow { height: 60vh; min-height: 360px; }
}
</style>
