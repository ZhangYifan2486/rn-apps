<script setup>
import { computed, nextTick, onActivated, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { ElAlert, ElButton, ElMessage } from 'element-plus'
import 'mapbox-gl/dist/mapbox-gl.css'
import { datacenterApi, messageApi, projectTaskApi } from '../api'
import LiquidGlass from '../components/LiquidGlass.vue'

defineOptions({ name: 'SituationView' })

const router = useRouter()
const mapContainer = ref()
const mapStatus = ref('loading')
const mapReady = ref(false)
const mapToken = import.meta.env.VITE_MAPBOX_ACCESS_TOKEN?.trim()
const mapStyle = import.meta.env.VITE_MAPBOX_SITUATION_STYLE_URL
  || import.meta.env.VITE_MAPBOX_STYLE_URL
  || 'mapbox://styles/mapbox/streets-v12'

const sites = ref([])
const servers = ref([])
const dataLoading = ref(false)
const errorMessage = ref('')
const unfinishedTasks = ref([])
const currentProjectId = ref(null)
const currentProjectName = ref('')
const taskLoading = ref(false)
const taskError = ref('')
const taskStatusLabels = { TODO: '待处理', IN_PROGRESS: '进行中' }

const messageExpanded = ref(true)
const messageLoading = ref(false)
const messageSending = ref(false)
const messageError = ref('')
const messageTotal = ref(0)
const messageList = ref([])
const messageInput = ref('')
const messageListRef = ref(null)
const messageTarget = ref('ALL')
const messageStaffOptions = ref([])
const messageStaffLoading = ref(false)
const messageStaffError = ref('')

let mapboxgl = null
let map = null
let popup = null
let markers = []
let resizeObserver = null
let resizeRaf = 0

const DEFAULT_CENTER = [104.065735, 30.659462]

const locatedSites = computed(() => sites.value.filter(hasValidLocation))
const onlineServerCount = computed(() => servers.value.filter((server) => server.pingStatus === 'UP').length)

function serverLatencyText(server) {
  if (server.pingStatus === 'DOWN') return '离线'
  if (server.pingLatencyMs == null) return server.pingStatus === 'UP' ? '—' : '检测中'
  return `${server.pingLatencyMs} ms`
}

function serverLatencyLevel(server) {
  if (server.pingStatus === 'DOWN') return 'is-offline'
  if (server.pingLatencyMs == null) return server.pingStatus === 'UP' ? 'is-good' : 'is-unknown'
  if (server.pingLatencyMs <= 50) return 'is-good'
  if (server.pingLatencyMs <= 150) return 'is-warn'
  return 'is-bad'
}

function hasValidLocation(site) {
  if (site?.longitude == null || site?.latitude == null) return false
  const lng = Number(site.longitude)
  const lat = Number(site.latitude)
  return Number.isFinite(lng) && Number.isFinite(lat)
    && lng >= -180 && lng <= 180 && lat >= -90 && lat <= 90
}

function serversForSite(siteId) {
  return servers.value.filter((server) => server.siteId === siteId)
}

function formatCoordinate(value) {
  return Number(value).toFixed(6)
}

function formatCoordinatePair(site) {
  return `${formatCoordinate(site.longitude)}, ${formatCoordinate(site.latitude)}`
}

async function loadData() {
  dataLoading.value = true
  errorMessage.value = ''
  try {
    const [siteRows, serverRows] = await Promise.all([
      datacenterApi.sites(),
      datacenterApi.servers(),
    ])
    sites.value = siteRows || []
    servers.value = serverRows || []
    if (mapReady.value) {
      renderMarkers()
      fitMapToSites()
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    dataLoading.value = false
  }
}

function flattenTasks(nodes, depth = 0) {
  const rows = []
  for (const task of nodes || []) {
    rows.push({ ...task, depth })
    rows.push(...flattenTasks(task.children || [], depth + 1))
  }
  return rows
}

function taskSummaryText(task) {
  const parts = [taskStatusLabels[task.status] || task.status || '待处理']
  if (task.ownerName) parts.push(task.ownerName)
  if (task.endDate) parts.push(`${task.endDate} 截止`)
  return parts.join(' · ')
}

async function loadUnfinishedTasks() {
  taskLoading.value = true
  taskError.value = ''
  try {
    const [projectRows, currentRow, staffRows] = await Promise.all([
      projectTaskApi.projects(),
      projectTaskApi.currentProject().catch(() => null),
      projectTaskApi.staffOptions().catch(() => []),
    ])
    const visibleProjects = (projectRows || []).filter((project) => project.status !== 'ARCHIVED')
    const project = visibleProjects.find((item) => item.id === currentRow?.id)
      || visibleProjects[0]
      || null
    if (!project) {
      currentProjectId.value = null
      currentProjectName.value = ''
      unfinishedTasks.value = []
      return
    }
    currentProjectId.value = project.id
    currentProjectName.value = project.name || ''
    const staffNameMap = new Map((staffRows || []).map((staff) => [staff.id, staff.name]))
    const taskRows = await projectTaskApi.tasks(project.id)
    unfinishedTasks.value = flattenTasks(taskRows)
      .filter((task) => !['COMPLETED', 'CANCELLED'].includes(task.status))
      .map((task) => ({
        ...task,
        ownerName: staffNameMap.get(task.ownerStaffId) || '',
      }))
  } catch (error) {
    taskError.value = error?.message || '未完成事务读取失败'
    unfinishedTasks.value = []
  } finally {
    taskLoading.value = false
  }
}

function formatMessageTime(value) {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  const date = new Date(text)
  if (Number.isNaN(date.getTime())) return text.slice(5, 16)
  const pad = (num) => String(num).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

async function scrollMessagesToBottom() {
  await nextTick()
  const el = messageListRef.value
  if (el) el.scrollTop = el.scrollHeight
}

async function loadMessages() {
  messageLoading.value = true
  messageError.value = ''
  try {
    const page = await messageApi.sentPage({ current: 1, size: 30 })
    const records = Array.isArray(page?.records) ? [...page.records].reverse() : []
    messageList.value = records
    messageTotal.value = Number(page?.total ?? records.length)
    await scrollMessagesToBottom()
  } catch (error) {
    messageError.value = error?.message || '消息读取失败'
  } finally {
    messageLoading.value = false
  }
}

const messageTargetLabel = computed(() => {
  if (messageTarget.value === 'ALL') {
    return '全体职员'
  }
  const staff = messageStaffOptions.value.find((item) => item.username === messageTarget.value)
  if (!staff) return messageTarget.value
  return staff.name ? `${staff.name}（${staff.username}）` : staff.username
})

function messageStaffLabel(staff) {
  if (!staff) return ''
  return staff.name ? `${staff.name}（${staff.username}）` : staff.username
}

async function loadMessageStaffOptions() {
  if (messageStaffLoading.value) return
  messageStaffLoading.value = true
  messageStaffError.value = ''
  try {
    const rows = await messageApi.staffOptions()
    messageStaffOptions.value = Array.isArray(rows) ? rows : []
    if (messageTarget.value !== 'ALL'
      && !messageStaffOptions.value.some((item) => item.username === messageTarget.value)) {
      messageTarget.value = 'ALL'
    }
  } catch (error) {
    messageStaffError.value = error?.message || '职员列表加载失败'
  } finally {
    messageStaffLoading.value = false
  }
}

async function toggleMessagePanel() {
  messageExpanded.value = !messageExpanded.value
  if (messageExpanded.value) {
    await loadMessages()
    if (!messageStaffOptions.value.length) {
      loadMessageStaffOptions()
    }
  }
}

async function handleSendMessage() {
  const content = messageInput.value.trim()
  if (!content) {
    messageError.value = '请输入消息内容'
    return
  }
  if (messageSending.value) return
  messageSending.value = true
  messageError.value = ''
  try {
    const payload = { title: '系统消息', content, type: 'SYSTEM' }
    if (messageTarget.value !== 'ALL') {
      payload.targetUsernames = [messageTarget.value]
    }
    await messageApi.send(payload)
    messageInput.value = ''
    await loadMessages()
    ElMessage.success(
      messageTarget.value === 'ALL'
        ? '消息已发送给全体职员，App 进入即可收到通知'
        : `消息已发送给 ${messageTargetLabel.value}`,
    )
  } catch (error) {
    messageError.value = error?.message || '消息发送失败'
  } finally {
    messageSending.value = false
  }
}

async function initializeMap() {
  destroyAll()
  mapStatus.value = 'loading'
  if (!mapToken) {
    mapStatus.value = 'missing-token'
    return
  }
  try {
    const { default: mapboxglLib } = await import('mapbox-gl')
    mapboxgl = mapboxglLib
    mapboxgl.accessToken = mapToken
    map = new mapboxgl.Map({
      container: mapContainer.value,
      style: mapStyle,
      center: DEFAULT_CENTER,
      zoom: 4.2,
      pitch: 55,
      bearing: -18,
      attributionControl: false,
      cooperativeGestures: true,
      antialias: true,
    })
    map.addControl(new mapboxgl.AttributionControl({ compact: true }), 'bottom-right')
    if (resizeObserver) resizeObserver.disconnect()
    resizeObserver = new ResizeObserver(scheduleMapResize)
    resizeObserver.observe(mapContainer.value)
    map.on('style.load', addBuildingsLayer)
    map.on('load', () => {
      mapStatus.value = 'ready'
      mapReady.value = true
      renderMarkers()
      fitMapToSites()
    })
    map.on('error', () => {
      if (mapStatus.value !== 'ready') {
        mapStatus.value = 'error'
      }
    })
  } catch {
    mapStatus.value = 'error'
  }
}

function addBuildingsLayer() {
  if (!map || map.getLayer('situation-3d-buildings')) return
  try {
    const style = map.getStyle()
    if (!style?.sources?.composite) return
    const labelLayer = style.layers?.find(
      (layer) => layer.type === 'symbol' && layer.layout?.['text-field'],
    )?.id
    map.addLayer({
      id: 'situation-3d-buildings',
      source: 'composite',
      'source-layer': 'building',
      filter: ['==', ['geometry-type'], 'Polygon'],
      type: 'fill-extrusion',
      minzoom: 13,
      paint: {
        'fill-extrusion-color': [
          'interpolate', ['linear'], ['coalesce', ['get', 'height'], 10],
          0, '#e8d3b0',
          30, '#d8b98c',
          100, '#c49a6c',
        ],
        'fill-extrusion-vertical-gradient': true,
        'fill-extrusion-height': [
          'interpolate', ['linear'], ['zoom'],
          13, 0,
          15, ['coalesce', ['get', 'height'], 12],
        ],
        'fill-extrusion-base': ['coalesce', ['get', 'min_height'], 0],
        'fill-extrusion-opacity': 0.9,
      },
    }, labelLayer)
  } catch {
    // 部分自定义样式无 building 瓦片层，忽略即可
  }
}

function renderMarkers() {
  if (!map || !mapboxgl) return
  markers.forEach((marker) => marker.remove())
  markers = []
  if (popup) {
    popup.remove()
    popup = null
  }
  for (const site of locatedSites.value) {
    const element = createMarkerElement(site)
    const marker = new mapboxgl.Marker({ element, anchor: 'center' })
      .setLngLat([Number(site.longitude), Number(site.latitude)])
      .addTo(map)
    markers.push(marker)
  }
}

function createMarkerElement(site) {
  const count = serversForSite(site.id).length
  const element = document.createElement('div')
  element.className = 'situation-marker'
  const pin = document.createElement('span')
  pin.className = 'situation-marker-pin'
  const pulse = document.createElement('span')
  pulse.className = 'situation-marker-pulse'
  pin.appendChild(pulse)
  const label = document.createElement('div')
  label.className = 'situation-marker-label'
  const strong = document.createElement('strong')
  strong.textContent = site.name || '未命名场地'
  const small = document.createElement('small')
  small.textContent = `${count} 台服务器 · ${site.address || '暂无地址'}`
  label.append(strong, small)
  element.append(pin, label)
  element.addEventListener('click', (event) => {
    event.stopPropagation()
    openSitePopup(site)
  })
  return element
}

function openSitePopup(site) {
  if (!map || !mapboxgl) return
  if (popup) popup.remove()
  popup = new mapboxgl.Popup({
    offset: 16,
    closeButton: true,
    maxWidth: '320px',
    className: 'situation-popup',
  })
    .setLngLat([Number(site.longitude), Number(site.latitude)])
    .setDOMContent(buildPopupNode(site))
    .addTo(map)
}

function buildPopupNode(site) {
  const siteServers = serversForSite(site.id)
  const online = siteServers.filter((server) => server.pingStatus === 'UP').length
  const container = document.createElement('div')
  container.className = 'situation-popup-content'

  const eyebrow = document.createElement('span')
  eyebrow.className = 'popup-eyebrow'
  eyebrow.textContent = 'SITE · 场地点位'

  const title = document.createElement('strong')
  title.className = 'popup-title'
  title.textContent = site.name || '未命名场地'

  const address = document.createElement('p')
  address.className = 'popup-address'
  address.textContent = site.address || '暂无地址信息'

  const coords = document.createElement('p')
  coords.className = 'popup-coords'
  coords.textContent = formatCoordinatePair(site)

  const stats = document.createElement('p')
  stats.className = 'popup-stats'
  stats.textContent = `绑定服务器 ${siteServers.length} 台 · 在线 ${online} 台`

  container.append(eyebrow, title, address, coords, stats)

  if (site.description) {
    const description = document.createElement('p')
    description.className = 'popup-description'
    description.textContent = site.description
    container.appendChild(description)
  }

  const actions = document.createElement('div')
  actions.className = 'popup-actions'
  const button = document.createElement('button')
  button.type = 'button'
  button.className = 'popup-action'
  button.textContent = '前往场地管理'
  button.addEventListener('click', () => {
    router.push({ name: 'datacenter-sites' })
  })
  actions.appendChild(button)
  container.appendChild(actions)

  return container
}

function fitMapToSites() {
  if (!map || !mapReady.value) return
  const located = locatedSites.value
  if (!located.length) {
    map.easeTo({
      center: DEFAULT_CENTER,
      zoom: 4.2,
      pitch: 55,
      bearing: -18,
      duration: 600,
    })
    return
  }
  if (located.length === 1) {
    map.easeTo({
      center: [Number(located[0].longitude), Number(located[0].latitude)],
      zoom: 11.5,
      pitch: 55,
      bearing: -18,
      duration: 800,
    })
    return
  }
  const lngs = located.map((site) => Number(site.longitude))
  const lats = located.map((site) => Number(site.latitude))
  const bounds = [
    [Math.min(...lngs), Math.min(...lats)],
    [Math.max(...lngs), Math.max(...lats)],
  ]
  const containerWidth = map.getContainer().clientWidth
  const compact = containerWidth < 820
  map.fitBounds(bounds, {
    padding: compact
      ? { top: 120, bottom: 90, left: 24, right: 24 }
      : { top: 130, bottom: 110, left: 360, right: 320 },
    maxZoom: 11,
    pitch: 55,
    bearing: -18,
    duration: 800,
  })
}

function scheduleMapResize() {
  if (!map || !mapContainer.value) return
  const rect = mapContainer.value.getBoundingClientRect()
  if (rect.width < 2 || rect.height < 2) return
  cancelAnimationFrame(resizeRaf)
  resizeRaf = requestAnimationFrame(() => {
    resizeRaf = 0
    if (map) map.resize()
  })
}

function destroyAll() {
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
  cancelAnimationFrame(resizeRaf)
  resizeRaf = 0
  if (popup) {
    popup.remove()
    popup = null
  }
  markers.forEach((marker) => marker.remove())
  markers = []
  if (map) {
    try {
      map.remove()
    } catch {
      // ignore
    }
    map = null
  }
  mapReady.value = false
}

onMounted(() => {
  loadData()
  loadUnfinishedTasks()
  loadMessages()
  loadMessageStaffOptions()
  initializeMap()
})

onActivated(async () => {
  await nextTick()
  if (map && mapReady.value) {
    map.resize()
  }
})

onBeforeUnmount(destroyAll)
</script>

<template>
  <section class="situation-page">
    <div class="situation-stage">
      <div ref="mapContainer" class="situation-map"></div>

      <!-- 左侧面板列：态势信息（顶） / 未完成事务（中） / 消息中心（底），统一宽度与间距 -->
      <div class="situation-left-column">
      <LiquidGlass class="situation-hero" :radius="16" :ior="2.4" :thickness="70" :bezel="36" :blur="10" tint-color="#f5f8ff" :tint-opacity="42" :specular-opacity="0.3">
        <span class="situation-eyebrow">SITUATION · 态势信息</span>
        <h1>态势信息</h1>
        <p>场地点位与资源态势总览 · Mapbox 彩色地图与三维建筑建模</p>
        <div class="hero-legend">
          <span><i class="legend-site"></i>场地点位</span>
          <span><i class="legend-building"></i>三维建筑建模</span>
        </div>
      </LiquidGlass>

      <LiquidGlass class="situation-task-panel" :radius="12" :ior="2.2" :thickness="52" :bezel="24" :blur="8" tint-color="#f5f8ff" :tint-opacity="38" :specular-opacity="0.25">
        <div class="task-panel-body">
          <div class="task-panel-head">
            <strong>未完成事务</strong>
            <span>{{ taskLoading ? '…' : unfinishedTasks.length }}</span>
          </div>
          <div v-if="currentProjectName" class="task-panel-project">{{ currentProjectName }}</div>
          <div v-if="unfinishedTasks.length" class="task-panel-list">
            <RouterLink
              v-for="task in unfinishedTasks"
              :key="task.id"
              :to="{ name: 'tasks', query: currentProjectId ? { projectId: currentProjectId } : {} }"
              class="task-item"
              :title="task.name"
            >
              <i class="task-item-dot" :class="task.status === 'IN_PROGRESS' ? 'is-progress' : 'is-todo'"></i>
              <span class="task-item-main">
                <strong :style="{ paddingLeft: `${task.depth * 12}px` }">{{ task.name }}</strong>
                <small>{{ taskSummaryText(task) }}</small>
              </span>
            </RouterLink>
          </div>
          <div v-else class="task-panel-empty">
            {{ taskLoading ? '正在读取事务数据…' : taskError || (currentProjectName ? '当前项目暂无未完成事务' : '暂无可用项目') }}
          </div>
          <!-- <RouterLink
            v-if="currentProjectId"
            :to="{ name: 'tasks', query: { projectId: currentProjectId } }"
            class="task-panel-link"
          >查看事务管理 →</RouterLink> -->
        </div>
      </LiquidGlass>

      <LiquidGlass
        class="situation-message-panel"
        :class="{ 'is-open': messageExpanded }"
        :radius="messageExpanded ? 24 : 14"
        :ior="2.4"
        :thickness="80"
        :bezel="40"
        :blur="10"
        tint-color="#f5f8ff"
        :tint-opacity="44"
        :specular-opacity="0.3"
      >
        <button type="button" class="message-toggle" @click="toggleMessagePanel">
          <span class="message-toggle-main">
            <i class="message-toggle-dot"></i>
            {{ messageExpanded ? '消息中心' : '消息' }}
          </span>
          <span class="message-toggle-count">{{ messageTotal }}条消息</span>
          <span class="message-toggle-arrow" :class="{ 'is-open': messageExpanded }">▾</span>
        </button>

        <div v-if="messageExpanded" class="message-phone">
          <div class="message-phone-tip">发送给{{ messageTargetLabel }} · App 进入时拉取并提醒</div>
          <div ref="messageListRef" class="message-list">
            <div v-if="messageLoading && !messageList.length" class="message-empty">
              正在读取消息…
            </div>
            <div v-else-if="messageError && !messageList.length" class="message-empty is-error">
              {{ messageError }}
            </div>
            <div v-else-if="!messageList.length" class="message-empty">
              暂无消息<br />发送第一条通知给职员吧
            </div>
            <div v-for="msg in messageList" :key="msg.id" class="message-bubble-row">
              <div class="message-bubble">
                <p>{{ msg.content }}</p>
                <small>
                  <span>{{ msg.receiverSummary || `发给 ${msg.receiverCount ?? 0} 位职员` }}</span>
                  <span>{{ formatMessageTime(msg.createdAt) }}</span>
                </small>
              </div>
            </div>
          </div>
          <div v-if="messageError && messageList.length" class="message-error-line">
            {{ messageError }}
          </div>
          <div class="message-target-row">
            <span class="message-target-label">发送对象</span>
            <select
              v-model="messageTarget"
              class="message-target-select"
              :disabled="messageSending"
            >
              <option value="ALL">全体职员</option>
              <option
                v-for="staff in messageStaffOptions"
                :key="staff.username"
                :value="staff.username"
              >{{ messageStaffLabel(staff) }}</option>
            </select>
            <span v-if="messageStaffLoading" class="message-target-tip">加载中…</span>
            <span v-else-if="messageStaffError" class="message-target-error">{{ messageStaffError }}</span>
          </div>
          <div class="message-input-row">
            <textarea
              v-model="messageInput"
              class="message-input"
              rows="1"
              maxlength="2000"
              :placeholder="`输入消息内容，发送给${messageTargetLabel}…`"
              :disabled="messageSending"
              @keydown.enter.exact.prevent="handleSendMessage"
            />
            <button
              type="button"
              class="message-send-btn"
              :disabled="messageSending || !messageInput.trim()"
              @click="handleSendMessage"
            >{{ messageSending ? '发送中' : '发送' }}</button>
          </div>
        </div>
      </LiquidGlass>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="situation-data-error"
      />

      <div class="situation-stats">
        <LiquidGlass class="stat-chip server-stat-card" :radius="12" :ior="2.2" :thickness="52" :bezel="24" :blur="8" tint-color="#f5f8ff" :tint-opacity="38" :specular-opacity="0.25">
          <span>服务器</span>
          <strong>{{ dataLoading ? '—' : `${onlineServerCount}/${servers.length}` }}</strong>
          <div class="server-latency">
            <span class="server-latency-title">延迟</span>
            <div v-if="servers.length" class="server-latency-list">
              <div v-for="server in servers" :key="server.id" class="server-latency-row">
                <i class="server-latency-dot" :class="serverLatencyLevel(server)"></i>
                <span class="server-latency-name">{{ server.name || '未命名服务器' }}</span>
                <span class="server-latency-value" :class="serverLatencyLevel(server)">
                  {{ serverLatencyText(server) }}
                </span>
              </div>
            </div>
            <span v-else class="server-latency-empty">
              {{ dataLoading ? '正在读取服务器数据…' : '暂无服务器' }}
            </span>
          </div>
        </LiquidGlass>
      </div>

      <div v-if="mapStatus !== 'ready'" class="situation-map-state" :class="`is-${mapStatus}`">
        <LiquidGlass v-if="mapStatus === 'missing-token'" class="state-card" :radius="16" :ior="2.2" :thickness="60" :bezel="30" :blur="8" tint-color="#f5f8ff" :tint-opacity="52">
          <strong>未配置 Mapbox Token</strong>
          <p>请在 <code>vue3-admin/.env.local</code> 中配置 <code>VITE_MAPBOX_ACCESS_TOKEN</code> 后重启前端。</p>
        </LiquidGlass>
        <LiquidGlass v-else-if="mapStatus === 'error'" class="state-card" :radius="16" :ior="2.2" :thickness="60" :bezel="30" :blur="8" tint-color="#f5f8ff" :tint-opacity="52">
          <strong>地图加载失败</strong>
          <p>请检查 Mapbox Token、样式配置与网络连接。</p>
          <el-button type="primary" plain size="small" @click="initializeMap">重试加载</el-button>
        </LiquidGlass>
        <div v-else class="state-loading">
          <span class="state-spinner"></span>
          <span>Mapbox 地图加载中…</span>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.situation-page {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
}
.situation-stage {
  position: relative;
  isolation: isolate;
  flex: 1;
  min-height: 0;
  overflow: hidden;
  border-radius: 22px;
  background: #e9eef7;
  box-shadow: 0 16px 40px -18px rgb(15 23 42 / 22%);
  container-type: inline-size;
}
.situation-map {
  position: absolute;
  inset: 0;
}
.situation-map :deep(.mapboxgl-canvas) { outline: none; }
.situation-map :deep(.mapboxgl-marker) { z-index: 4; }
.situation-map :deep(.mapboxgl-ctrl) { z-index: 5; }
.situation-map :deep(.mapboxgl-popup) { z-index: 6; }
.situation-map :deep(.mapboxgl-ctrl-attrib) {
  border-radius: 8px 0 0 0;
  background: rgba(8, 15, 28, 0.82);
  color: #c2d3ea;
}
.situation-map :deep(.mapboxgl-ctrl-attrib a) { color: #c2d3ea !important; }
.situation-map :deep(.mapboxgl-ctrl-attrib-button) { filter: invert(0.85); }

/* 左侧三块面板统一列布局（态势信息 / 未完成事务 / 消息中心）：同宽、同左对齐、统一间距 */
.situation-left-column {
  position: absolute;
  z-index: 10;
  top: 20px;
  bottom: 20px;
  left: 20px;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 12px;
  width: min(340px, calc(100% - 40px));
  pointer-events: none;
}
.situation-left-column > * {
  position: relative;
  z-index: 1;
  top: auto;
  right: auto;
  bottom: auto;
  left: auto;
  /* liquid-glass 会在行内 style 写入 width: fit-content / height: auto，需用 !important 覆盖以保证统一宽度 */
  width: 100% !important;
  max-width: none !important;
  pointer-events: auto;
}
.situation-hero {
  display: block;
  flex: 0 0 auto;
  padding: 15px 18px;
  color: #0f1b33;
}
.situation-eyebrow {
  display: block;
  color: #1d4ed8;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.16em;
}
.situation-hero h1 {
  margin: 6px 0 5px;
  color: #0b1a33;
  font-size: 25px;
  font-weight: 800;
  letter-spacing: 0.04em;
}
.situation-hero p {
  margin: 0;
  color: #334155;
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.6;
}
.hero-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 12px;
  color: #1f2937;
  font-size: 11.5px;
}
.hero-legend span { display: inline-flex; align-items: center; gap: 6px; }
.legend-site {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #38bdf8;
  box-shadow: 0 0 10px rgba(56, 189, 248, 0.9);
}
.legend-building {
  width: 10px;
  height: 10px;
  border-radius: 2px;
  background: linear-gradient(135deg, #f3ddb8, #c49a6c);
  box-shadow: 0 0 8px rgba(216, 185, 140, 0.75);
}

.situation-stats {
  position: absolute;
  z-index: 10;
  top: 20px;
  right: -34px;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 10px;
  width: 216px;
  max-width: 252px;
}
.stat-chip {
  min-width: 92px;
  padding: 9px 13px;
}
.stat-chip > span {
  display: block;
  color: #334155;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.05em;
}
.stat-chip > strong {
  display: block;
  margin-top: 2px;
  color: #0b1a33;
  font-family: 'Manrope', sans-serif;
  font-size: 20px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.stat-chip.server-stat-card {
  width: 100%;
  min-width: 0;
  padding: 10px 13px 12px;
}
.server-latency {
  display: grid;
  gap: 6px;
  margin-top: 9px;
  border-top: 1px solid rgba(15, 23, 42, 0.12);
  padding-top: 8px;
}
.server-latency-title {
  color: #475569;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.05em;
}
.server-latency-list {
  display: grid;
  gap: 5px;
  max-height: 164px;
  overflow-y: auto;
  padding-right: 2px;
}
.server-latency-row {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  color: #1f2937;
  font-size: 12px;
  line-height: 1.45;
}
.server-latency-dot {
  width: 7px;
  height: 7px;
  flex: 0 0 7px;
  border-radius: 50%;
  background: #94a3b8;
}
.server-latency-dot.is-good { background: #16a34a; box-shadow: 0 0 6px rgba(22, 163, 74, 0.55); }
.server-latency-dot.is-warn { background: #f59e0b; box-shadow: 0 0 6px rgba(245, 158, 11, 0.55); }
.server-latency-dot.is-bad { background: #ef4444; box-shadow: 0 0 6px rgba(239, 68, 68, 0.55); }
.server-latency-dot.is-offline,
.server-latency-dot.is-unknown { background: #94a3b8; }
.server-latency-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.server-latency-value {
  flex: 0 0 auto;
  color: #0b1a33;
  font-family: 'Manrope', sans-serif;
  font-size: 11.5px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.server-latency-value.is-good { color: #15803d; }
.server-latency-value.is-warn { color: #b45309; }
.server-latency-value.is-bad { color: #b91c1c; }
.server-latency-value.is-offline,
.server-latency-value.is-unknown { color: #64748b; }
.server-latency-empty {
  color: #475569;
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.5;
  letter-spacing: 0;
}

/* ---------- 左下角：可展开手机样式消息聊天面板（替代原场地点位面板） ---------- */
.situation-message-panel {
  flex: 0 1 auto;
  min-width: 0;
  min-height: 0;
  margin-top: auto;
  /*
   * liquid-glass 内部结构为 .lg-backdrop + .lg-content > slot，
   * 宿主不是直接父级，因此不要在宿主上做 flex 排版，
   * 展开面板内部用「折叠栏固定高度 + 内容区绝对定位」布局。
   */
  display: block;
  padding: 0;
  overflow: hidden;
  color: #0f1b33;
}
.situation-message-panel.is-open {
  /* 展开为固定高度；列空间不足时由 flex 自动压缩，不遮挡上方事务面板 */
  height: 460px !important;
  border-radius: 24px;
}
.message-toggle {
  display: flex;
  align-items: center;
  gap: 6px;
  box-sizing: border-box;
  width: 100%;
  height: 38px;
  border: 0;
  background: transparent;
  padding: 0 14px;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s ease;
}
.message-toggle:hover { background: rgba(255, 255, 255, 0.45); }
.message-toggle-main {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: #334155;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.05em;
  white-space: nowrap;
}
.message-toggle-dot {
  width: 7px;
  height: 7px;
  flex: 0 0 7px;
  border-radius: 50%;
  background: #4f6ef7;
  box-shadow: 0 0 7px rgba(79, 110, 247, 0.6);
}
.message-toggle-count {
  margin-left: auto;
  color: #1d4ed8;
  font-family: 'Manrope', sans-serif;
  font-size: 12.5px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.message-toggle-arrow {
  color: #64748b;
  font-size: 12px;
  line-height: 1;
  transition: transform 0.2s ease;
}
.message-toggle-arrow.is-open { transform: rotate(180deg); }
.message-phone {
  position: absolute;
  top: 38px;
  right: 0;
  bottom: 0;
  left: 0;
  display: flex;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  border-top: 1px solid rgba(15, 23, 42, 0.1);
}
.message-phone-tip {
  overflow: hidden;
  border-bottom: 1px solid rgba(15, 23, 42, 0.08);
  padding: 7px 14px;
  background: linear-gradient(180deg, rgba(239, 246, 255, 0.82), rgba(248, 250, 255, 0.25));
  color: #64748b;
  font-size: 10.5px;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.message-list {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  gap: 10px;
  overflow-y: auto;
  padding: 11px 12px;
  background:
    radial-gradient(circle at 100% 0, rgba(79, 110, 247, 0.1), transparent 55%),
    linear-gradient(180deg, rgba(241, 245, 255, 0.65), rgba(255, 255, 255, 0.45));
  scrollbar-width: thin;
  scrollbar-color: rgba(100, 116, 139, 0.35) transparent;
}
.message-list::-webkit-scrollbar { width: 4px; }
.message-list::-webkit-scrollbar-thumb {
  border-radius: 999px;
  background: rgba(100, 116, 139, 0.35);
}
.message-empty {
  margin: auto;
  padding: 18px 6px;
  color: #64748b;
  font-size: 12px;
  font-weight: 500;
  line-height: 1.65;
  text-align: center;
}
.message-empty.is-error { color: #b91c1c; }
.message-bubble-row {
  display: flex;
  justify-content: flex-end;
}
.message-bubble {
  max-width: 86%;
  border-radius: 14px 14px 5px 14px;
  padding: 9px 11px 8px;
  background: linear-gradient(135deg, #4f6ef7, #3b5be8);
  color: #ffffff;
  box-shadow: 0 5px 12px -6px rgba(59, 91, 232, 0.65);
}
.message-bubble p {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}
.message-bubble small {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 6px;
  color: rgba(255, 255, 255, 0.78);
  font-size: 10px;
  line-height: 1.4;
}
.message-error-line {
  padding: 4px 12px 5px;
  color: #b91c1c;
  font-size: 11px;
}
.message-target-row {
  display: flex;
  align-items: center;
  gap: 8px;
  border-top: 1px solid rgba(15, 23, 42, 0.1);
  padding: 9px 12px 0;
  background: rgba(255, 255, 255, 0.62);
}
.message-target-label {
  flex: 0 0 auto;
  color: #475569;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.message-target-select {
  flex: 1;
  min-width: 0;
  height: 30px;
  border: 1px solid #dbe3f0;
  border-radius: 10px;
  background: #ffffff;
  padding: 0 8px;
  color: #0f172a;
  font: inherit;
  font-size: 12px;
  outline: none;
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}
.message-target-select:focus {
  border-color: #7b92f9;
  box-shadow: 0 0 0 2px rgba(79, 110, 247, 0.12);
}
.message-target-select:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}
.message-target-tip {
  flex: 0 0 auto;
  color: #64748b;
  font-size: 10.5px;
  white-space: nowrap;
}
.message-target-error {
  overflow: hidden;
  color: #b91c1c;
  font-size: 10.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.message-input-row {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 8px 12px 12px;
  background: rgba(255, 255, 255, 0.62);
}
.message-input {
  flex: 1;
  min-width: 0;
  height: 38px;
  max-height: 70px;
  resize: none;
  box-sizing: border-box;
  border: 1px solid #dbe3f0;
  border-radius: 16px;
  background: #ffffff;
  padding: 9px 12px;
  color: #0f172a;
  font: inherit;
  font-size: 13px;
  line-height: 1.45;
  outline: none;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}
.message-input:focus {
  border-color: #7b92f9;
  box-shadow: 0 0 0 2px rgba(79, 110, 247, 0.12);
}
.message-input:disabled { opacity: 0.65; }
.message-send-btn {
  height: 38px;
  flex: 0 0 auto;
  border: 0;
  border-radius: 16px;
  background: #4f6ef7;
  padding: 0 14px;
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: background 0.16s ease, opacity 0.16s ease;
}
.message-send-btn:hover:not(:disabled) { background: #3b5be8; }
.message-send-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.situation-task-panel {
  /*
   * liquid-glass 内部有 .lg-content 包裹 slot，宿主无法直接当 flex 容器排布子元素，
   * 因此内部用 .task-panel-body 承载纵向 flex，列表才能正确收缩并内部滚动。
   */
  display: block;
  flex: 0 1 auto;
  min-width: 0;
  min-height: 0;
  padding: 10px 12px 11px;
  overflow: hidden;
  color: #0f1b33;
}
.task-panel-body {
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  width: 100%;
  height: 100%;
  min-height: 0;
}
.task-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.12);
  padding-bottom: 8px;
}
.task-panel-head strong {
  color: #0f1b33;
  font-size: 12px;
  letter-spacing: 0.03em;
}
.task-panel-head span {
  border-radius: 999px;
  background: rgba(180, 83, 9, 0.14);
  padding: 2px 8px;
  color: #b45309;
  font-family: 'Manrope', sans-serif;
  font-size: 11.5px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.task-panel-project {
  overflow: hidden;
  margin-top: 6px;
  color: #475569;
  font-size: 11px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.task-panel-list {
  display: grid;
  flex: 0 1 auto;
  gap: 2px;
  min-height: 0;
  max-height: 150px;
  overflow-x: hidden;
  overflow-y: auto;
  margin-top: 7px;
  padding-right: 2px;
}
.task-item {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  border-radius: 8px;
  padding: 6px;
  color: inherit;
  text-decoration: none;
  transition: background 0.16s ease;
}
.task-item:hover { background: rgba(255, 255, 255, 0.55); }
.task-item-dot {
  width: 7px;
  height: 7px;
  flex: 0 0 7px;
  margin-top: 5px;
  border-radius: 50%;
  background: #f59e0b;
  box-shadow: 0 0 6px rgba(245, 158, 11, 0.5);
}
.task-item-dot.is-progress {
  background: #3b82f6;
  box-shadow: 0 0 6px rgba(59, 130, 246, 0.55);
}
.task-item-main {
  display: grid;
  min-width: 0;
  gap: 2px;
}
.task-item-main strong {
  overflow: hidden;
  color: #0f1b33;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.task-item-main small {
  overflow: hidden;
  color: #475569;
  font-size: 10.5px;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.task-panel-empty {
  margin-top: 8px;
  color: #475569;
  font-size: 11.5px;
  line-height: 1.55;
}
.task-panel-link {
  display: inline-block;
  margin-top: 8px;
  border-top: 1px solid rgba(15, 23, 42, 0.1);
  padding-top: 7px;
  color: #1d4ed8;
  font-size: 11.5px;
  font-weight: 700;
  text-decoration: none;
}
.task-panel-link:hover { color: #0b3aa8; }

.situation-data-error {
  position: absolute;
  z-index: 12;
  top: 20px;
  left: 50%;
  width: min(420px, calc(100% - 40px));
  transform: translateX(-50%);
}

.situation-map-state {
  position: absolute;
  z-index: 11;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: rgba(5, 10, 20, 0.72);
  color: #cfe0ff;
  font-size: 13px;
  text-align: center;
}
.situation-map-state.is-loading { background: rgba(5, 10, 20, 0.45); }
.state-card {
  max-width: 420px;
  padding: 20px 22px;
}
.state-card strong { display: block; margin-bottom: 8px; color: #0f1b33; font-size: 15px; }
.state-card p { margin: 0 0 12px; color: #334155; font-size: 12px; line-height: 1.65; }
.state-card code {
  border-radius: 5px;
  padding: 1px 5px;
  background: rgba(79, 110, 247, 0.14);
  color: #1d4ed8;
  font-size: 11px;
}
.state-loading { display: inline-flex; align-items: center; gap: 10px; color: #a8bcda; }
.state-spinner {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(125, 163, 255, 0.3);
  border-top-color: #60a5fa;
  border-radius: 50%;
  animation: situation-spin 0.9s linear infinite;
}

.situation-map :deep(.situation-marker) {
  display: block;
  width: 0;
  height: 0;
  cursor: pointer;
}
.situation-map :deep(.situation-marker-pin) {
  position: absolute;
  left: 0;
  top: 0;
  width: 14px;
  height: 14px;
  transform: translate(-50%, -50%);
  border: 2px solid rgba(255, 255, 255, 0.92);
  border-radius: 50%;
  background: #38bdf8;
  box-shadow: 0 0 0 4px rgba(56, 189, 248, 0.22), 0 0 22px rgba(56, 189, 248, 0.9);
}
.situation-map :deep(.situation-marker-pulse) {
  position: absolute;
  left: 50%;
  top: 50%;
  width: 14px;
  height: 14px;
  transform: translate(-50%, -50%);
  border: 1px solid rgba(125, 211, 252, 0.85);
  border-radius: 50%;
  animation: situation-pulse 2.2s ease-out infinite;
}
.situation-map :deep(.situation-marker-label) {
  position: absolute;
  left: 14px;
  top: -24px;
  display: grid;
  min-width: 108px;
  max-width: 220px;
  gap: 3px;
  border: 1px solid rgba(96, 165, 250, 0.34);
  border-radius: 9px;
  padding: 7px 10px;
  background: rgba(7, 14, 27, 0.9);
  backdrop-filter: blur(8px);
  box-shadow: 0 8px 20px rgb(2 8 23 / 45%);
  white-space: nowrap;
  pointer-events: auto;
}
.situation-map :deep(.situation-marker-label strong) {
  overflow: hidden;
  color: #f1f7ff;
  font-size: 12px;
  text-overflow: ellipsis;
}
.situation-map :deep(.situation-marker-label small) {
  overflow: hidden;
  color: #b9d3f5;
  font-size: 11px;
  text-overflow: ellipsis;
}

.situation-map :deep(.situation-popup .mapboxgl-popup-content) {
  border: 1px solid rgba(96, 165, 250, 0.36);
  border-radius: 13px;
  padding: 14px 16px 13px;
  background: rgba(8, 15, 29, 0.94);
  box-shadow: 0 18px 40px rgb(2 8 23 / 55%);
  color: #e8f0ff;
}
.situation-map :deep(.situation-popup .mapboxgl-popup-tip) {
  border-top-color: rgba(8, 15, 29, 0.94);
  border-bottom-color: rgba(8, 15, 29, 0.94);
}
.situation-map :deep(.situation-popup .mapboxgl-popup-close-button) {
  right: 6px;
  top: 6px;
  color: #8fa6c8;
  font-size: 16px;
}
.situation-map :deep(.situation-popup .mapboxgl-popup-close-button:hover) {
  background: rgba(96, 165, 250, 0.16);
  color: #eaf2ff;
}
.situation-map :deep(.situation-popup-content) { display: grid; gap: 5px; }
.situation-map :deep(.popup-eyebrow) {
  color: #9dc3ff;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}
.situation-map :deep(.popup-title) {
  color: #f3f8ff;
  font-size: 15px;
  line-height: 1.45;
}
.situation-map :deep(.popup-address),
.situation-map :deep(.popup-coords),
.situation-map :deep(.popup-stats),
.situation-map :deep(.popup-description) {
  margin: 0;
  color: #b8cce6;
  font-size: 12px;
  line-height: 1.6;
  word-break: break-all;
}
.situation-map :deep(.popup-coords) {
  color: #7fb3ff;
  font-family: 'Manrope', sans-serif;
  font-variant-numeric: tabular-nums;
}
.situation-map :deep(.popup-stats) { color: #c3d5ef; }
.situation-map :deep(.popup-description) {
  margin-top: 3px;
  border-top: 1px solid rgba(125, 163, 255, 0.14);
  padding-top: 7px;
  color: #a8bcda;
}
.situation-map :deep(.popup-actions) { margin-top: 7px; }
.situation-map :deep(.popup-action) {
  border: 1px solid rgba(96, 165, 250, 0.4);
  border-radius: 8px;
  padding: 5px 11px;
  background: rgba(96, 165, 250, 0.14);
  color: #bfe0ff;
  font-size: 11px;
  cursor: pointer;
  transition: background 0.16s ease, color 0.16s ease;
}
.situation-map :deep(.popup-action:hover) {
  background: rgba(96, 165, 250, 0.28);
  color: #ffffff;
}

@keyframes situation-pulse {
  from { transform: translate(-50%, -50%) scale(1); opacity: 0.9; }
  to { transform: translate(-50%, -50%) scale(3.2); opacity: 0; }
}
@keyframes situation-spin {
  to { transform: rotate(360deg); }
}

@media (max-width: 1000px) {
  .situation-stage { height: calc(100vh - 150px); min-height: 560px; }
  .situation-left-column {
    top: 16px;
    bottom: 16px;
    left: 16px;
    width: min(300px, calc(100% - 32px));
    gap: 10px;
  }
  .situation-hero { padding: 14px 16px; }
  .situation-hero h1 { font-size: 21px; }
  .situation-hero p { display: none; }
  .situation-stats {
    top: 20px;
    right: -12px;
    left: auto;
    max-width: 252px;
  }
  .stat-chip { min-width: 76px; padding: 7px 10px; }
  .stat-chip > strong { font-size: 16px; }
  .task-panel-list { max-height: 110px; }
  .situation-message-panel.is-open { height: 420px !important; }
}

@media (max-width: 640px) {
  .situation-stage { height: calc(100vh - 130px); min-height: 540px; border-radius: 16px; }
  .situation-left-column {
    top: 12px;
    bottom: 12px;
    left: 12px;
    width: min(300px, calc(100% - 24px));
    gap: 8px;
  }
  .situation-hero { padding: 12px 14px; }
  .situation-stats { top: 104px; left: 12px; gap: 6px; max-width: calc(100% - 24px); }
  .stat-chip { min-width: 66px; padding: 6px 8px; }
  .stat-chip > span { font-size: 10.5px; }
  .task-panel-list { max-height: 104px; }
  .situation-message-panel.is-open { height: 360px !important; }
  .hero-legend { margin-top: 8px; }
}

/* ---------- 地图容器内部浮层自适应 ---------- */
@container (max-width: 980px) {
  .situation-left-column {
    top: 16px;
    bottom: 16px;
    left: 16px;
    width: min(300px, calc(100% - 32px));
    gap: 10px;
  }
  .situation-hero { padding: 14px 16px; }
  .situation-hero h1 { font-size: 22px; }
  .situation-stats {
    top: 16px;
    right: -12px;
    max-width: 252px;
    gap: 8px;
  }
  .task-panel-list { max-height: 110px; }
  .stat-chip {
    min-width: 82px;
    padding: 8px 11px;
  }
  .stat-chip > strong { font-size: 18px; }
  .situation-message-panel.is-open { height: 420px !important; }
}

@container (max-width: 760px) {
  .situation-left-column {
    top: 12px;
    bottom: 12px;
    left: 12px;
    width: min(280px, calc(100% - 24px));
    gap: 8px;
  }
  .situation-hero { padding: 12px 14px; }
  .situation-eyebrow { font-size: 10.5px; }
  .situation-hero h1 {
    margin: 4px 0;
    font-size: 19px;
  }
  .situation-hero p { font-size: 12px; }
  .hero-legend {
    margin-top: 8px;
    gap: 6px 12px;
    font-size: 11px;
  }
  .situation-stats {
    top: 12px;
    right: -10px;
    width: 196px;
    max-width: 200px;
    gap: 6px;
  }
  .stat-chip {
    min-width: 0;
    padding: 7px 9px;
  }
  .stat-chip.server-stat-card {
    width: 100%;
    min-width: 0;
    padding: 7px 10px 9px;
  }
  .task-panel-list { max-height: 84px; }
  .stat-chip > span { font-size: 10.5px; }
  .stat-chip > strong {
    margin-top: 1px;
    font-size: 15px;
  }
  .situation-message-panel.is-open { height: 380px !important; }
  .message-toggle { padding: 0 12px; }
}

@container (max-width: 520px) {
  .situation-left-column {
    top: 12px;
    bottom: 12px;
    left: 12px;
    width: calc(100% - 24px);
    gap: 8px;
  }
  .situation-hero {
    padding: 10px 12px;
  }
  .situation-hero p,
  .hero-legend { display: none; }
  .situation-hero h1 {
    margin: 3px 0 0;
    font-size: 17px;
  }
  .situation-stats {
    width: 160px;
    max-width: 168px;
  }
  .stat-chip.server-stat-card {
    width: 100%;
  }
  .server-latency-list { max-height: 118px; }
  .situation-message-panel.is-open { height: 340px !important; }
  .task-panel-list { max-height: 90px; }
  .stat-chip > strong { font-size: 14px; }
}

@media (max-width: 640px) {
  .situation-left-column { width: calc(100% - 24px); }
  .situation-hero {
    align-self: flex-start;
    width: min(300px, calc(100% - 190px)) !important;
  }
  .situation-stats { max-width: calc(50% - 12px); }
  .situation-task-panel {
    align-self: flex-end;
    width: min(196px, calc(50% - 14px)) !important;
  }
  .task-panel-list { max-height: 96px; }
}

@media (max-height: 820px) {
  .task-panel-list { max-height: 90px; }
}

@media (max-height: 700px) {
  .situation-hero { padding: 12px 15px; }
  .situation-hero h1 {
    margin: 4px 0;
    font-size: 20px;
  }
  .hero-legend { margin-top: 8px; }
  .task-panel-list { max-height: 72px; }
}
</style>
