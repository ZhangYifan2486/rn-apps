<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue'
import { ElAlert, ElButton, ElDialog, ElInput } from 'element-plus'
import Map from 'ol/Map'
import View from 'ol/View'
import Feature from 'ol/Feature'
import Point from 'ol/geom/Point'
import TileLayer from 'ol/layer/Tile'
import VectorLayer from 'ol/layer/Vector'
import OSM from 'ol/source/OSM'
import VectorSource from 'ol/source/Vector'
import { fromLonLat, toLonLat } from 'ol/proj'
import { defaults as defaultControls, ScaleLine } from 'ol/control'
import Style from 'ol/style/Style'
import CircleStyle from 'ol/style/Circle'
import Fill from 'ol/style/Fill'
import Stroke from 'ol/style/Stroke'
import 'ol/ol.css'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  longitude: { type: [Number, String], default: null },
  latitude: { type: [Number, String], default: null },
  address: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'confirm'])

const DEFAULT_CENTER = { longitude: 104.065735, latitude: 30.659462 }

const mapEl = ref(null)
const selectedPoint = ref(null)
const reverseAddress = ref('')
const addressLoading = ref(false)
const searchKeyword = ref('')
const searching = ref(false)
const searchResults = ref([])
const message = ref('')

let map = null
let markerSource = null
let reverseAbort = null

const canConfirm = computed(() => !!selectedPoint.value)

function roundSix(value) {
  return Math.round(Number(value) * 1_000_000) / 1_000_000
}

function parsePoint(longitude, latitude) {
  if (longitude == null || latitude == null || longitude === '' || latitude === '') return null
  const lon = Number(longitude)
  const lat = Number(latitude)
  if (!Number.isFinite(lon) || !Number.isFinite(lat)) return null
  if (lon < -180 || lon > 180 || lat < -90 || lat > 90) return null
  return { longitude: roundSix(lon), latitude: roundSix(lat) }
}

function markerStyle() {
  return new Style({
    image: new CircleStyle({
      radius: 13,
      fill: new Fill({ color: 'rgba(79, 110, 247, 0.18)' }),
      stroke: new Stroke({ color: 'rgba(79, 110, 247, 0.45)', width: 1 }),
    }),
  })
}

function innerMarkerStyle() {
  return new Style({
    image: new CircleStyle({
      radius: 6,
      fill: new Fill({ color: '#4f6ef7' }),
      stroke: new Stroke({ color: '#ffffff', width: 2 }),
    }),
  })
}

function handleOpened() {
  selectedPoint.value = parsePoint(props.longitude, props.latitude)
  reverseAddress.value = props.address || ''
  searchKeyword.value = ''
  searchResults.value = []
  message.value = ''
  nextTick(() => {
    initMap()
    window.setTimeout(() => map?.updateSize(), 80)
  })
}

function initMap() {
  if (!mapEl.value) return
  destroyMap()

  markerSource = new VectorSource()
  const outerSource = new VectorSource()
  const initial = selectedPoint.value || DEFAULT_CENTER

  map = new Map({
    target: mapEl.value,
    layers: [
      new TileLayer({
        source: new OSM(),
      }),
      new VectorLayer({
        source: outerSource,
        style: markerStyle(),
      }),
      new VectorLayer({
        source: markerSource,
        style: innerMarkerStyle(),
      }),
    ],
    view: new View({
      center: fromLonLat([initial.longitude, initial.latitude]),
      zoom: selectedPoint.value ? 15 : 5,
      maxZoom: 19,
    }),
    controls: defaultControls({ attribution: true, rotate: false }).extend([new ScaleLine()]),
  })

  map.set('outerSource', outerSource)
  map.on('singleclick', (event) => {
    const [lon, lat] = toLonLat(event.coordinate)
    setPoint(lon, lat, { center: false, reverse: true })
  })

  if (selectedPoint.value) {
    updateMarker(selectedPoint.value.longitude, selectedPoint.value.latitude)
  }
}

function destroyMap() {
  if (reverseAbort) {
    reverseAbort.abort()
    reverseAbort = null
  }
  if (map) {
    map.setTarget(undefined)
    map = null
  }
  markerSource = null
}

function updateMarker(longitude, latitude) {
  if (!map || !markerSource) return
  const feature = new Feature({ geometry: new Point(fromLonLat([longitude, latitude])) })
  markerSource.clear()
  markerSource.addFeature(feature)
  const outerSource = map.get('outerSource')
  if (outerSource) {
    const outer = new Feature({ geometry: new Point(fromLonLat([longitude, latitude])) })
    outerSource.clear()
    outerSource.addFeature(outer)
  }
}

function setPoint(longitude, latitude, options = {}) {
  const lon = roundSix(longitude)
  const lat = roundSix(latitude)
  if (!Number.isFinite(lon) || !Number.isFinite(lat)
    || lon < -180 || lon > 180 || lat < -90 || lat > 90) {
    message.value = '坐标超出有效范围，请重新选点'
    return
  }
  selectedPoint.value = { longitude: lon, latitude: lat }
  message.value = ''
  updateMarker(lon, lat)
  if (options.center && map) {
    map.getView().animate({
      center: fromLonLat([lon, lat]),
      zoom: options.zoom || 15,
      duration: 250,
    })
  }
  if (options.reverse) {
    reverseGeocode(lon, lat)
  }
}

async function reverseGeocode(longitude, latitude) {
  if (reverseAbort) reverseAbort.abort()
  const controller = new AbortController()
  reverseAbort = controller
  addressLoading.value = true
  const timeoutId = window.setTimeout(() => controller.abort(), 9000)
  try {
    const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${latitude}&lon=${longitude}&accept-language=zh-CN&zoom=18`
    const response = await fetch(url, {
      signal: controller.signal,
      headers: { Accept: 'application/json' },
    })
    if (!response.ok) throw new Error('reverse failed')
    const data = await response.json()
    if (data?.display_name) {
      reverseAddress.value = String(data.display_name).slice(0, 255)
    } else {
      reverseAddress.value = ''
      message.value = '已获取坐标，但未匹配到详细地址，可在表单中手动填写地址'
    }
  } catch (error) {
    if (error?.name !== 'AbortError') {
      reverseAddress.value = ''
      message.value = '已获取坐标；地址反查暂不可用，请在表单中手动填写地址'
    }
  } finally {
    window.clearTimeout(timeoutId)
    if (reverseAbort === controller) {
      reverseAbort = null
      addressLoading.value = false
    }
  }
}

async function searchPlace() {
  const keyword = searchKeyword.value.trim()
  if (!keyword) {
    message.value = '请输入要搜索的地点或地址'
    return
  }
  searching.value = true
  searchResults.value = []
  message.value = ''
  try {
    const url = `https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&accept-language=zh-CN&q=${encodeURIComponent(keyword)}`
    const response = await fetch(url, { headers: { Accept: 'application/json' } })
    if (!response.ok) throw new Error('search failed')
    const data = await response.json()
    searchResults.value = Array.isArray(data)
      ? data
        .map((item) => ({
          name: item.display_name || '',
          longitude: Number(item.lon),
          latitude: Number(item.lat),
        }))
        .filter((item) => Number.isFinite(item.longitude) && Number.isFinite(item.latitude))
      : []
    if (!searchResults.value.length) {
      message.value = '未找到匹配地点，请尝试更具体的地址或直接在地图上点击选点'
    }
  } catch {
    message.value = '地址检索暂不可用（需联网访问 Nominatim），请直接在地图上点击选点'
  } finally {
    searching.value = false
  }
}

function chooseResult(item) {
  reverseAddress.value = String(item.name || '').slice(0, 255)
  searchResults.value = []
  message.value = ''
  setPoint(item.longitude, item.latitude, { center: true, zoom: 15 })
}

function confirm() {
  if (!selectedPoint.value) return
  emit('confirm', {
    longitude: selectedPoint.value.longitude,
    latitude: selectedPoint.value.latitude,
    address: (reverseAddress.value || props.address || '').trim().slice(0, 255),
  })
  emit('update:modelValue', false)
}

onBeforeUnmount(destroyMap)
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="地图选点"
    width="min(920px, 96vw)"
    top="5vh"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
    @opened="handleOpened"
    @closed="destroyMap"
  >
    <div class="location-picker">
      <div class="picker-search">
        <el-input
          v-model="searchKeyword"
          clearable
          placeholder="搜索地点或地址，例如：成都市天府广场"
          @keyup.enter="searchPlace"
        />
        <el-button type="primary" :loading="searching" @click="searchPlace">搜索地点</el-button>
      </div>

      <div v-if="searchResults.length" class="search-results">
        <button
          v-for="(item, index) in searchResults"
          :key="index"
          type="button"
          class="search-result"
          @click="chooseResult(item)"
        >
          {{ item.name }}
        </button>
      </div>

      <el-alert v-if="message" :title="message" type="warning" show-icon :closable="false" />

      <div class="picker-map-wrap">
        <div ref="mapEl" class="picker-map"></div>
        <span class="picker-map-hint">在地图上点击即可选点</span>
      </div>

      <div class="picker-info">
        <div class="coord-box">
          <span>经度（WGS84）</span>
          <strong>{{ selectedPoint ? selectedPoint.longitude.toFixed(6) : '未选择' }}</strong>
        </div>
        <div class="coord-box">
          <span>纬度（WGS84）</span>
          <strong>{{ selectedPoint ? selectedPoint.latitude.toFixed(6) : '未选择' }}</strong>
        </div>
        <div class="address-box">
          <span>识别地址</span>
          <p>{{ addressLoading ? '正在根据坐标反查地址…' : (reverseAddress || '点击地图选点后自动生成，或手动填写地址') }}</p>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :disabled="!canConfirm" @click="confirm">使用该位置</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.location-picker { display: grid; gap: 12px; }
.picker-search { display: flex; gap: 8px; }
.picker-search :deep(.el-input) { flex: 1; }
.search-results { display: grid; max-height: 168px; overflow-y: auto; border: 1px solid #e4eaf2; border-radius: 10px; background: #fff; }
.search-result { border: 0; border-bottom: 1px solid #f1f4f9; padding: 10px 12px; background: transparent; color: #34445e; font-size: 12px; line-height: 1.5; text-align: left; cursor: pointer; }
.search-result:last-child { border-bottom: 0; }
.search-result:hover { background: #f5f8ff; color: #3f5fd6; }
.picker-map-wrap { position: relative; overflow: hidden; border: 1px solid #e3e9f2; border-radius: 12px; }
.picker-map { width: 100%; height: 380px; background: #eef2f7; }
.picker-map-hint { position: absolute; top: 10px; left: 10px; border-radius: 999px; padding: 4px 10px; background: rgba(255, 255, 255, 0.92); color: #526077; font-size: 11px; box-shadow: 0 2px 8px rgb(20 40 70 / 12%); pointer-events: none; }
.picker-info { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.coord-box, .address-box { border: 1px solid #e8eef6; border-radius: 10px; padding: 10px 12px; background: #f8fafd; }
.coord-box span, .address-box span { display: block; color: #8b97aa; font-size: 11px; }
.coord-box strong { display: block; margin-top: 4px; color: #24344f; font-family: 'Manrope', sans-serif; font-size: 13px; font-variant-numeric: tabular-nums; }
.address-box { grid-column: 1 / -1; }
.address-box p { margin: 4px 0 0; color: #46546c; font-size: 12px; line-height: 1.5; word-break: break-all; }
.picker-map-wrap :deep(.ol-attribution) { border-radius: 8px 0 0 0; background: rgba(255, 255, 255, 0.85); font-size: 10px; }
.picker-map-wrap :deep(.ol-scale-line) { background: rgba(255, 255, 255, 0.85); }
@media (max-width: 640px) {
  .picker-map { height: 300px; }
  .picker-search { flex-direction: column; }
  .picker-info { grid-template-columns: 1fr; }
}
</style>
