<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import 'mapbox-gl/dist/mapbox-gl.css'
import {
  ElAlert,
  ElButton,
  ElForm,
  ElFormItem,
  ElInput,
  ElRadioButton,
  ElRadioGroup,
} from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const formRef = ref()
const mapContainer = ref()
const errorMessage = ref('')
const submitting = ref(false)
const loginOpen = ref(false)
const pinnedOpen = ref(false)
const mapStatus = ref('loading')
const loginType = ref('ADMIN')
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, whitespace: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

let map
const mapToken = import.meta.env.VITE_MAPBOX_ACCESS_TOKEN?.trim()

function openLogin() {
  loginOpen.value = true
  pinnedOpen.value = true
}

function closeLogin() {
  loginOpen.value = false
  pinnedOpen.value = false
}

function handleEntryLeave(event) {
  const focusRemainsInLogin = event.currentTarget.contains(document.activeElement)
  if (!pinnedOpen.value && !focusRemainsInLogin) {
    loginOpen.value = false
  }
}

async function initializeMap() {
  if (!mapToken) {
    mapStatus.value = 'missing-token'
    return
  }

  try {
    const { default: mapboxgl } = await import('mapbox-gl')
    mapboxgl.accessToken = mapToken
    map = new mapboxgl.Map({
      container: mapContainer.value,
      style: import.meta.env.VITE_MAPBOX_STYLE_URL || 'mapbox://styles/mapbox/streets-v12',
      center: [2.2932, 48.8600],
      zoom: 16,
      pitch: 56,
      bearing: -17,
      attributionControl: false,
      // 登录页地图仅允许拖动平移，禁用缩放、旋转、倾斜及其他交互
      dragPan: true,
      dragRotate: false,
      scrollZoom: false,
      doubleClickZoom: false,
      boxZoom: false,
      keyboard: false,
      touchZoomRotate: false,
      touchPitch: false,
      cooperativeGestures: false,
    })
    map.addControl(new mapboxgl.AttributionControl({ compact: true }), 'bottom-left')
    map.on('style.load', () => {
      if (map.getLayer('login-3d-buildings')) return
      const labelLayer = map.getStyle().layers.find(
        (layer) => layer.type === 'symbol' && layer.layout?.['text-field'],
      )?.id
      map.addLayer({
        id: 'login-3d-buildings',
        source: 'composite',
        'source-layer': 'building',
        filter: ['==', ['get', 'extrude'], 'true'],
        type: 'fill-extrusion',
        minzoom: 14,
        paint: {
          'fill-extrusion-color': '#ffffff',
          'fill-extrusion-vertical-gradient': false,
          'fill-extrusion-height': [
            'interpolate', ['linear'], ['zoom'],
            14, 0,
            15, ['get', 'height'],
          ],
          'fill-extrusion-base': ['coalesce', ['get', 'min_height'], 0],
          'fill-extrusion-opacity': 1,
        },
      }, labelLayer)
    })
    map.on('load', () => {
      mapStatus.value = 'ready'
    })
    map.on('error', () => {
      mapStatus.value = 'error'
    })
  } catch {
    mapStatus.value = 'error'
  }
}

async function submit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  errorMessage.value = ''
  submitting.value = true
  try {
    await auth.login(form, loginType.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    submitting.value = false
  }
}

onMounted(initializeMap)
onBeforeUnmount(() => {
  map?.remove()
})
</script>

<template>
  <main class="login-page" :class="{ 'login-is-open': loginOpen }">
    <div ref="mapContainer" class="login-map" aria-hidden="true"></div>
    <header class="login-heading">
      <span class="brand-mark brand-mark-large">Y</span>
      <div>
        <span class="eyebrow">YIFAN ADMINISTRATION</span>
        <h1>一帆管理控制台</h1>
        <p>让每一次管理，都清晰有序</p>
      </div>
    </header>

    <div class="map-status" aria-live="polite">
      <span class="map-status-dot" :class="`is-${mapStatus}`"></span>
      <span v-if="mapStatus === 'ready'">MAPBOX · 埃菲尔铁塔 · 巴黎</span>
      <span v-else-if="mapStatus === 'missing-token'">请在 vue3-admin/.env.local 配置 Mapbox Token</span>
      <span v-else-if="mapStatus === 'error'">地图加载失败，请检查 Token、样式配置和网络</span>
      <span v-else>地图加载中</span>
    </div>

    <section
      class="login-access"
      :class="{ 'is-open': loginOpen }"
      aria-label="后台登录入口"
      @mouseenter="loginOpen = true"
      @mouseleave="handleEntryLeave"
      @focusin="loginOpen = true"
      @focusout="handleEntryLeave"
    >
      <section v-if="loginOpen" class="login-card" aria-label="后台登录">
        <div class="login-card-heading">
          <div>
            <span class="eyebrow">SECURE ACCESS</span>
            <h2>欢迎回来</h2>
            <p>选择账号类型并登录</p>
          </div>
          <el-button
            class="login-close"
            text
            aria-label="关闭登录面板"
            @click="closeLogin"
          >×</el-button>
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="login-form"
          @submit.prevent="submit"
        >
          <el-form-item label="登录身份">
            <el-radio-group v-model="loginType" size="large" class="login-type-switch">
              <el-radio-button value="ADMIN">管理员</el-radio-button>
              <el-radio-button value="STAFF">职员</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model.trim="form.username"
              autocomplete="username"
              placeholder="请输入用户名"
              size="large"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              autocomplete="current-password"
              placeholder="请输入密码"
              size="large"
              @keyup.enter="submit"
            />
          </el-form-item>

          <el-alert
            v-if="errorMessage"
            :title="errorMessage"
            type="error"
            show-icon
            :closable="false"
            class="login-alert"
          />
          <el-button
            class="login-submit"
            type="primary"
            native-type="submit"
            :loading="submitting"
            size="large"
          >
            {{ submitting ? '正在登录…' : loginType === 'STAFF' ? '登录职员工作台' : '登录管理后台' }}
            <span v-if="!submitting" aria-hidden="true">→</span>
          </el-button>
        </el-form>
        <p class="login-footnote">内部管理系统 · 请使用已分配的账号</p>
      </section>

      <el-button
        class="login-trigger"
        type="primary"
        aria-label="打开后台登录"
        :aria-expanded="loginOpen"
        @mouseenter="openLogin"
        @click="openLogin"
      >
        <!-- <span class="trigger-indicator" aria-hidden="true"></span> -->
        登录后台
      </el-button>
    </section>

    <div class="login-copyright">© {{ new Date().getFullYear() }} Yifan Console</div>
  </main>
</template>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  min-height: 100dvh;
  overflow: hidden;
  color: #f5f8ff;
  background: #101923;
}

.login-map {
  position: absolute;
  inset: 0;
}

.login-map { z-index: 0; }

.login-heading {
  position: absolute;
  z-index: 2;
  top: clamp(32px, 7vh, 76px);
  left: clamp(24px, 6vw, 88px);
  display: flex;
  align-items: center;
  gap: 16px;
  pointer-events: none;
  text-shadow: 0 2px 14px rgb(0 0 0 / 72%);
}

.brand-mark-large {
  width: 52px;
  height: 52px;
  border: 1px solid rgb(255 255 255 / 28%);
  border-radius: 17px;
  background: rgb(255 255 255 / 12%);
  color: white;
  font-size: 24px;
  backdrop-filter: blur(12px);
}

.login-heading .eyebrow,
.login-card .eyebrow {
  display: block;
  margin-bottom: 7px;
  color: #d7e6f5;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .16em;
}

.login-card .eyebrow {
  color: #1d4ed8;
}

.login-heading h1 {
  margin: 0;
  color: #fff;
  font-size: clamp(20px, 3vw, 27px);
  font-weight: 600;
  letter-spacing: .04em;
}

.login-heading p {
  margin: 7px 0 0;
  color: rgb(255 255 255 / 90%);
  font-size: 13px;
  line-height: 1.5;
}

.map-status {
  position: absolute;
  z-index: 2;
  bottom: 28px;
  left: clamp(24px, 6vw, 88px);
  display: flex;
  align-items: center;
  gap: 9px;
  border-radius: 999px;
  padding: 4px 10px;
  background: rgb(10 20 31 / 58%);
  color: rgb(255 255 255 / 94%);
  font-size: 11.5px;
  letter-spacing: .04em;
  pointer-events: none;
  text-shadow: 0 1px 5px rgb(0 0 0 / 65%);
}

.map-status-dot,
.trigger-indicator {
  width: 7px;
  height: 7px;
  flex: 0 0 7px;
  border-radius: 50%;
  background: #7d8b99;
}
.map-status-dot.is-ready,
.trigger-indicator { background: #69d6a4; box-shadow: 0 0 12px rgb(105 214 164 / 75%); }
.map-status-dot.is-error,
.map-status-dot.is-missing-token { background: #edbc6c; }

.login-access {
  position: fixed;
  z-index: 5;
  right: clamp(18px, 4vw, 56px);
  bottom: clamp(24px, 7vh, 68px);
}

.login-trigger {
  height: 50px;
  gap: 10px;
  border: 1px solid rgb(255 255 255 / 24%);
  border-radius: 999px;
  padding: 0 19px;
  background: rgb(18 31 43 / 82%);
  box-shadow: 0 12px 36px rgb(0 0 0 / 28%);
  color: #f7fbff;
  backdrop-filter: blur(14px);
}
.login-trigger:hover { border-color: rgb(255 255 255 / 48%); background: #1c3446; }

.login-card {
  position: absolute;
  right: 0;
  bottom: calc(100% + 12px);
  isolation: isolate;
  width: min(420px, calc(100vw - 32px));
  box-sizing: border-box;
  max-height: min(560px, calc(100dvh - 170px));
  overflow-x: hidden;
  overflow-y: auto;
  border: 1px solid rgba(255, 255, 255, 0.64);
  border-radius: 24px;
  padding: 28px;
  background:
    linear-gradient(135deg, rgba(255, 255, 255, 0.92) 0%, rgba(255, 255, 255, 0.82) 46%, rgba(219, 232, 255, 0.86) 100%),
    radial-gradient(130% 150% at 12% 0%, rgba(255, 255, 255, 0.66), transparent 56%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.95),
    inset 0 -1px 0 rgba(126, 166, 255, 0.32),
    inset 1px 0 0 rgba(255, 255, 255, 0.6),
    inset -1px 0 0 rgba(255, 255, 255, 0.5),
    0 24px 70px -24px rgba(24, 46, 110, 0.45),
    0 4px 14px rgba(24, 46, 110, 0.12);
  backdrop-filter: blur(20px) saturate(170%);
  -webkit-backdrop-filter: blur(20px) saturate(170%);
  color: #0f172a;
  animation: panel-in 180ms ease-out;
}

.login-card::before {
  position: absolute;
  z-index: 0;
  inset: 0;
  border-radius: inherit;
  padding: 1px;
  background: linear-gradient(
    135deg,
    rgba(255, 255, 255, 0.95),
    rgba(255, 255, 255, 0.18) 34%,
    rgba(125, 180, 255, 0.5) 66%,
    rgba(255, 255, 255, 0.72)
  );
  content: '';
  opacity: 0.7;
  pointer-events: none;
  -webkit-mask: linear-gradient(#000 0 0) content-box, linear-gradient(#000 0 0);
  -webkit-mask-composite: xor;
  mask: linear-gradient(#000 0 0) content-box, linear-gradient(#000 0 0);
  mask-composite: exclude;
}

.login-card::after {
  position: absolute;
  z-index: 0;
  inset: 0;
  border-radius: inherit;
  background:
    linear-gradient(115deg, rgba(255, 255, 255, 0.34) 0%, rgba(255, 255, 255, 0.06) 28%, transparent 46%),
    radial-gradient(120% 90% at 100% 100%, rgba(160, 196, 255, 0.2), transparent 60%);
  content: '';
  pointer-events: none;
}

.login-card > * {
  position: relative;
  z-index: 1;
}

.login-card-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 22px;
}
.login-card-heading h2 {
  margin: 0;
  color: #0b1a33;
  font-size: 24px;
  font-weight: 800;
}
.login-card-heading p {
  margin: 7px 0 0;
  color: #334155;
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.5;
}
.login-close {
  margin: -8px -10px 0 0;
  color: #475569;
  font-size: 24px;
  font-weight: 700;
}
.login-close:hover { color: #0f172a; }

.login-form { display: grid; }
.login-form :deep(.el-form-item) {
  display: block;
  margin-bottom: 18px;
}
.login-form :deep(.el-form-item__label) {
  display: block;
  height: auto;
  margin-bottom: 7px;
  padding: 0;
  color: #1f2937;
  font-size: 12px;
  font-weight: 700;
  line-height: 1.5;
}
.login-form :deep(.el-form-item__content),
.login-form :deep(.el-input) { width: 100%; }
.login-form :deep(.el-input__wrapper) {
  min-height: 44px;
  background: rgba(255, 255, 255, 0.55);
  box-shadow: 0 0 0 1px rgba(15, 23, 42, 0.14) inset;
  transition: box-shadow 160ms ease, background 160ms ease;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 0 0 1px #4d92ff inset, 0 0 0 3px rgb(77 146 255 / 18%);
}
.login-form :deep(.el-input__inner) {
  color: #0f172a;
  font-weight: 600;
}
.login-form :deep(.el-input__inner::placeholder) {
  color: #64748b;
  font-weight: 500;
}
.login-submit {
  width: 100%;
  min-height: 45px;
  margin-top: 7px;
  gap: 8px;
  font-weight: 600;
  letter-spacing: .04em;
}
.login-alert { margin: 0 0 13px; }
.login-footnote {
  margin: 19px 0 0;
  border-top: 1px solid rgba(15, 23, 42, 0.12);
  padding-top: 14px;
  color: #475569;
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.55;
  text-align: center;
}

.login-copyright {
  position: absolute;
  z-index: 2;
  right: 28px;
  bottom: 17px;
  border-radius: 999px;
  padding: 3px 9px;
  background: rgb(10 20 31 / 42%);
  color: rgb(255 255 255 / 85%);
  font-size: 11px;
  pointer-events: none;
  text-shadow: 0 1px 5px rgb(0 0 0 / 65%);
}

:global(.mapboxgl-ctrl-attrib) {
  color: #344054 !important;
  background: rgb(255 255 255 / 76%) !important;
}
:global(.mapboxgl-ctrl-attrib a) { color: #344054 !important; }

@keyframes panel-in {
  from { opacity: 0; transform: translateY(8px) scale(.985); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@media (max-width: 600px) {
  .login-map { inset: -10%; }
  .login-heading { top: 34px; left: 22px; gap: 12px; }
  .login-is-open .login-heading { opacity: 0; }
  .brand-mark-large { width: 44px; height: 44px; border-radius: 14px; font-size: 20px; }
  .login-heading p { font-size: 11px; }
  .map-status { bottom: 18px; left: 22px; max-width: 58vw; font-size: 10.5px; }
  .login-access {
    right: 16px;
    bottom: 18px;
    left: 16px;
    display: flex;
    justify-content: flex-end;
  }
  .login-card {
    position: fixed;
    right: 16px;
    bottom: 82px;
    width: min(420px, calc(100vw - 32px));
    max-height: calc(100dvh - 120px);
    padding: 22px 20px;
  }
  .login-card-heading { margin-bottom: 18px; }
  .login-form :deep(.el-form-item) { margin-bottom: 14px; }
  .login-footnote { margin-top: 16px; padding-top: 12px; }
  .login-copyright { right: 18px; bottom: 18px; }
}

@media (prefers-reduced-motion: reduce) {
  .login-card { animation: none; }
}
</style>
