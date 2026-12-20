<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput, ElMessage } from 'element-plus'
import { agentApi } from '../api'
import { useAuthStore } from '../stores/auth'

const DEFAULT_WELCOME = '你好，我是 Yifan AI 助手。可以按权限查询财产、项目事务、机房、员工、市场和访客数据。涉及业务变更，我会先列出明细，等你确认。'
const QUICK_PROMPTS = [
  '查看待审批的访客申请单',
  '查看员工待审批记录',
  '查询场地和服务器列表',
  '查看项目及事务',
  '查询库存和出入库流水',
  '查看订阅到期情况',
]
const PREVIEW_STATUS_LABELS = {
  PENDING: '待确认',
  PROCESSING: '执行中',
  EXECUTED: '已执行',
  CANCELLED: '已取消',
  EXPIRED: '已过期',
}
const MAX_ATTACHMENTS = 4
const MAX_FILE_BYTES = 5 * 1024 * 1024
const IMAGE_EXT_RE = /\.(png|jpe?g|webp|gif)$/i
const SHEET_EXT_RE = /\.(xlsx|csv)$/i

const auth = useAuthStore()
const router = useRouter()

const profile = ref({
  name: 'Yifan AI 助手',
  welcomeMessage: DEFAULT_WELCOME,
  enabled: true,
  hasApiKey: true,
})
const open = ref(false)
const loading = ref(false)
const messages = ref([])
const input = ref('')
const conversationId = ref('')
const bodyRef = ref(null)
const pendingAttachments = ref([])
const fileInputRef = ref(null)
let messageSeed = 0
let attachmentSeed = 0

const isAdmin = computed(() => auth.userType === 'ADMIN')
const disabled = computed(() => profile.value.enabled === false || profile.value.hasApiKey === false)
const attachDisabled = computed(() => disabled.value || loading.value || pendingAttachments.value.length >= MAX_ATTACHMENTS)
const canSend = computed(() => !loading.value && !disabled.value && (Boolean(input.value.trim()) || pendingAttachments.value.length > 0))

function nextId() {
  messageSeed += 1
  return `agent-msg-${Date.now()}-${messageSeed}`
}

function ensureWelcome() {
  if (messages.value.length > 0) return
  messages.value.push(reactive({
    id: nextId(),
    role: 'assistant',
    content: profile.value.welcomeMessage || DEFAULT_WELCOME,
    previews: [],
  }))
}

function scrollToBottom() {
  nextTick(() => {
    const el = bodyRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

async function openChat() {
  open.value = true
  ensureWelcome()
  scrollToBottom()
}

function goConfig() {
  open.value = false
  router.push({ name: 'agent-config' })
}

function fileToDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result || ''))
    reader.onerror = () => reject(new Error('文件读取失败'))
    reader.readAsDataURL(file)
  })
}

function pickFiles() {
  if (attachDisabled.value) {
    if (pendingAttachments.value.length >= MAX_ATTACHMENTS) {
      ElMessage.warning(`单次最多上传 ${MAX_ATTACHMENTS} 个附件`)
    }
    return
  }
  fileInputRef.value?.click()
}

function classifyFile(file) {
  const name = file.name || ''
  const mime = (file.type || '').toLowerCase()
  if (/\.xls$/i.test(name)) return 'legacy-sheet'
  if (['image/png', 'image/jpeg', 'image/jpg', 'image/webp', 'image/gif'].includes(mime) || IMAGE_EXT_RE.test(name)) {
    return 'image'
  }
  if (SHEET_EXT_RE.test(name) || mime.includes('spreadsheet') || mime.includes('excel') || mime.includes('csv')) {
    return 'spreadsheet'
  }
  return 'unsupported'
}

function onFilesPicked(event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  if (!files.length) return
  for (const file of files) {
    if (pendingAttachments.value.length >= MAX_ATTACHMENTS) {
      ElMessage.warning(`单次最多上传 ${MAX_ATTACHMENTS} 个附件`)
      break
    }
    const name = file.name || '未命名文件'
    const kind = classifyFile(file)
    if (kind === 'legacy-sheet') {
      ElMessage.warning(`暂不支持旧版 .xls 表格「${name}」，请另存为 .xlsx 或 .csv 后上传`)
      continue
    }
    if (kind === 'unsupported') {
      ElMessage.warning(`不支持的文件「${name}」，仅支持图片（PNG/JPG/WEBP/GIF）或表格（XLSX/CSV）`)
      continue
    }
    if (file.size > MAX_FILE_BYTES) {
      ElMessage.warning(`「${name}」不能超过 5 MB`)
      continue
    }
    attachmentSeed += 1
    pendingAttachments.value.push(reactive({
      uid: `agent-att-${Date.now()}-${attachmentSeed}`,
      kind,
      name,
      size: file.size,
      mimeType: file.type || (kind === 'spreadsheet'
        ? (/\.csv$/i.test(name) ? 'text/csv' : 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet')
        : 'image/png'),
      file,
      previewUrl: kind === 'image' ? URL.createObjectURL(file) : '',
    }))
  }
}

function removePendingAttachment(uid) {
  const index = pendingAttachments.value.findIndex((item) => item.uid === uid)
  if (index < 0) return
  const [removed] = pendingAttachments.value.splice(index, 1)
  if (removed?.previewUrl) URL.revokeObjectURL(removed.previewUrl)
}

async function send(text) {
  const content = (text ?? input.value).trim()
  if (loading.value) return
  const files = pendingAttachments.value.slice()
  if (!content && files.length === 0) return
  if (!open.value) open.value = true
  if (disabled.value) {
    ElMessage.warning(profile.value.enabled === false ? 'AI 助手已停用，请先在 Agent 配置中启用' : '尚未配置模型 API Key，请先完成 Agent 配置')
    return
  }
  ensureWelcome()
  loading.value = true

  let payloadAttachments = []
  if (files.length > 0) {
    try {
      payloadAttachments = await Promise.all(files.map(async (item) => ({
        kind: item.kind,
        name: item.name,
        mimeType: item.mimeType,
        data: await fileToDataUrl(item.file),
      })))
    } catch (error) {
      loading.value = false
      ElMessage.error(error.message || '读取附件失败，请重试')
      return
    }
  }

  input.value = ''
  pendingAttachments.value = []

  const displayAttachments = files.map((item) => ({
    uid: item.uid,
    kind: item.kind,
    name: item.name,
    size: item.size,
    previewUrl: item.previewUrl,
  }))

  const history = messages.value
    .filter((item) => !item.error && !item.pending && (item.role === 'user' || item.role === 'assistant'))
    .slice(-20)
    .map((item) => ({
      role: item.role,
      content: item.content || (item.attachments?.length
        ? `（发送了附件：${item.attachments.map((att) => att.name).join('、')}）` : ''),
    }))
    .filter((item) => item.content)

  messages.value.push(reactive({
    id: nextId(),
    role: 'user',
    content,
    attachments: displayAttachments,
    previews: [],
  }))
  const assistant = reactive({ id: nextId(), role: 'assistant', content: '', previews: [], pending: true, error: false })
  messages.value.push(assistant)
  scrollToBottom()

  try {
    const data = await agentApi.chat({
      conversationId: conversationId.value || undefined,
      message: content,
      history,
      attachments: payloadAttachments.length ? payloadAttachments : undefined,
    })
    if (data?.conversationId) conversationId.value = data.conversationId
    assistant.content = data?.reply || '（模型未返回文字回复）'
    assistant.previews = (data?.previews || []).map((preview) => reactive({ ...preview, busy: false }))
  } catch (error) {
    assistant.error = true
    assistant.content = error.message || '对话失败，请稍后重试'
  } finally {
    assistant.pending = false
    loading.value = false
    scrollToBottom()
  }
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    send()
  }
}

const fieldNames = {
  id: '记录 ID', name: '名称', title: '标题', status: '状态', amount: '金额', action: '方向',
  delta: '增减数量', quantity: '数量', remark: '备注', staffId: '职员 ID', projectId: '项目 ID',
  taskId: '关联事务 ID', productName: '商品名称', warehouse: '仓库', recipient: '收款方',
  startDate: '开始日期', endDate: '结束日期', startTime: '开始时间', endTime: '结束时间',
  ownerStaffId: '负责人 ID', participantStaffIds: '参与人 ID', description: '描述', category: '分类',
  serviceId: '服务 ID', serverId: '服务器 ID', visitorId: '访客 ID', deviceId: '设备 ID',
}
function previewFields(parameters) {
  try {
    return JSON.parse(parameters)
  } catch {
    return { parameters }
  }
}

function resultFor(preview, id) {
  return (preview.results || []).find((item) => item.id === id)
}

async function confirmPreview(preview) {
  if (preview.busy || preview.status !== 'PENDING') return
  preview.busy = true
  try {
    const updated = await agentApi.confirmPreview(preview.id, preview.image)
    Object.assign(preview, updated, { busy: false })
    const failed = (updated.results || []).filter((item) => !item.success).length
    if (failed > 0) {
      ElMessage.warning(`执行完成，其中 ${failed} 条未成功`)
    } else {
      ElMessage.success('已确认执行')
    }
  } catch (error) {
    preview.busy = false
    ElMessage.error(error.message || '执行失败')
  }
}

async function cancelPreview(preview) {
  if (preview.busy || preview.status !== 'PENDING') return
  preview.busy = true
  try {
    const updated = await agentApi.cancelPreview(preview.id)
    Object.assign(preview, updated, { busy: false })
    ElMessage.info('已取消本次批量操作')
  } catch (error) {
    preview.busy = false
    ElMessage.error(error.message || '取消失败')
  }
}

onMounted(async () => {
  try {
    const data = await agentApi.profile()
    if (data) {
      profile.value = {
        ...profile.value,
        ...data,
        welcomeMessage: data.welcomeMessage === '你好，我是 Yifan AI 助手。可以让我查询场地、服务器、访客申请单、员工待审批记录、项目事务或资产，也可以帮你预览并批量处理这些数据。' ? DEFAULT_WELCOME : data.welcomeMessage || DEFAULT_WELCOME,
      }
    }
  } catch {
    // 简介获取失败时保留默认文案，不影响对话入口
  }
})
</script>

<template>
  <div class="agent-root">
    <transition name="agent-pop">
      <section v-if="open" class="agent-panel" aria-label="AI 助手对话面板">
        <header class="agent-header">
          <div class="agent-header-main">
            <span class="agent-avatar agent-avatar--sm">
              <svg viewBox="0 0 64 64" aria-hidden="true">
                <defs>
                  <linearGradient id="agentHeadGradSm" x1="0" y1="0" x2="1" y2="1">
                    <stop offset="0%" stop-color="#7ce7ff" />
                    <stop offset="100%" stop-color="#5b7cff" />
                  </linearGradient>
                </defs>
                <line x1="32" y1="4" x2="32" y2="14" stroke="#9ff3ff" stroke-width="3" stroke-linecap="round" />
                <circle cx="32" cy="4" r="3" fill="#c6fbff" />
                <rect x="12" y="14" width="40" height="28" rx="12" fill="url(#agentHeadGradSm)" />
                <rect x="18" y="22" width="28" height="14" rx="7" fill="#0b1b3a" />
                <circle cx="25" cy="29" r="3.2" fill="#8ff6ff" />
                <circle cx="39" cy="29" r="3.2" fill="#8ff6ff" />
                <path d="M24 50c0-5 3.6-8 8-8s8 3 8 8" fill="#cfe8ff" />
              </svg>
            </span>
            <span class="agent-header-text">
              <strong>{{ profile.name || 'Yifan AI 助手' }}</strong>
              <small>
                <span class="agent-dot" :class="{ 'is-off': profile.enabled === false }"></span>
                {{ profile.enabled === false ? '已停用' : '在线 · 内部数据助手' }}
              </small>
            </span>
          </div>
          <div class="agent-header-actions">
            <button type="button" class="agent-icon-btn" title="关闭" @click="open = false">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M6 6l12 12M18 6 6 18" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" />
              </svg>
            </button>
          </div>
        </header>

        <div v-if="profile.enabled === false" class="agent-banner">
          AI 助手当前已在配置中停用，启用后才能继续对话。
        </div>
        <div v-else-if="isAdmin && profile.hasApiKey === false" class="agent-banner agent-banner--warn">
          <span>尚未配置模型 API Key，暂时无法发起对话。</span>
          <button type="button" class="agent-link" @click="goConfig">去配置</button>
        </div>

        <div ref="bodyRef" class="agent-body">
          <div v-for="msg in messages" :key="msg.id" class="agent-msg" :class="`agent-msg--${msg.role}`">
            <span v-if="msg.role === 'assistant'" class="agent-avatar agent-avatar--xs">
              <svg viewBox="0 0 64 64" aria-hidden="true">
                <rect x="12" y="14" width="40" height="28" rx="12" fill="#6bd8ff" />
                <rect x="18" y="22" width="28" height="14" rx="7" fill="#0b1b3a" />
                <circle cx="25" cy="29" r="3.2" fill="#a9fbff" />
                <circle cx="39" cy="29" r="3.2" fill="#a9fbff" />
              </svg>
            </span>
            <div class="agent-msg-main">
              <div v-if="msg.attachments?.length" class="agent-msg-attachments">
                <template v-for="att in msg.attachments" :key="att.uid">
                  <img
                    v-if="att.kind === 'image'"
                    class="agent-msg-image"
                    :src="att.previewUrl"
                    :alt="att.name"
                    :title="att.name"
                  />
                  <div v-else class="agent-msg-file" :title="att.name">
                    <span class="agent-file-badge">表</span>
                    <span class="agent-msg-file-name">{{ att.name }}</span>
                  </div>
                </template>
              </div>
              <div
                v-if="msg.role === 'assistant' || msg.content"
                class="agent-bubble"
                :class="{ 'is-error': msg.error }"
              >
                <span v-if="msg.pending" class="agent-typing"><i></i><i></i><i></i></span>
                <template v-else>{{ msg.content }}</template>
              </div>

              <div
                v-for="preview in msg.previews"
                :key="preview.id"
                class="agent-preview"
              >
                <div class="agent-preview-head">
                  <div class="agent-preview-heading">
                    <strong>{{ preview.title }}</strong>
                    <p>{{ preview.summary }}</p>
                  </div>
                  <span class="agent-preview-status" :class="`is-${String(preview.status || '').toLowerCase()}`">
                    {{ PREVIEW_STATUS_LABELS[preview.status] || preview.status }}
                  </span>
                </div>

                <div v-if="preview.parameters" class="agent-fields">
                  <div v-for="(value, key) in previewFields(preview.parameters)" :key="key">
                    <span>{{ fieldNames[key] || key }}</span>
                    <strong>{{ value === null ? '清空' : JSON.stringify(value) }}</strong>
                  </div>
                </div>
                <ul class="agent-preview-items">
                  <li
                    v-for="item in preview.items || []"
                    :key="item.id"
                    :class="{ 'is-blocked': item.allowed === false }"
                  >
                    <div v-if="!preview.parameters" class="agent-preview-row">
                      <span class="agent-preview-label">{{ item.label || `#${item.id}` }}</span>
                      <span class="agent-preview-change">
                        <span class="agent-pill">{{ item.before || '—' }}</span>
                        <span class="agent-arrow">→</span>
                        <span class="agent-pill agent-pill--after">{{ item.after || '—' }}</span>
                      </span>
                    </div>
                    <p v-if="item.allowed === false && item.reason" class="agent-preview-reason">{{ item.reason }}</p>
                    <p
                      v-if="preview.status === 'EXECUTED' && resultFor(preview, item.id)"
                      class="agent-preview-result"
                      :class="{ 'is-fail': !resultFor(preview, item.id).success }"
                    >
                      {{ resultFor(preview, item.id).success ? '✓ ' : '✕ ' }}{{ resultFor(preview, item.id).message }}
                    </p>
                  </li>
                </ul>

                <label v-if="preview.status === 'PENDING' && preview.imageField" class="agent-upload">
                  {{ preview.imageField === 'proofImageUrl' ? '凭证图片' : '图片' }}（可选，确认后上传并替换原图）
                  <input type="file" accept="image/png,image/jpeg,image/gif" :disabled="preview.busy"
                         @change="preview.image = $event.target.files?.[0]" />
                </label>
                <div v-if="preview.status === 'PENDING'" class="agent-preview-actions">
                  <button
                    type="button"
                    class="agent-btn agent-btn--ghost"
                    :disabled="preview.busy"
                    @click="cancelPreview(preview)"
                  >取消</button>
                  <button
                    type="button"
                    class="agent-btn agent-btn--primary"
                    :disabled="preview.busy"
                    @click="confirmPreview(preview)"
                  >{{ preview.busy ? '处理中…' : '确认执行' }}</button>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-if="messages.length <= 1 && !loading" class="agent-quick">
          <button
            v-for="question in QUICK_PROMPTS"
            :key="question"
            type="button"
            class="agent-chip"
            @click="send(question)"
          >{{ question }}</button>
        </div>

        <footer class="agent-composer">
          <div v-if="pendingAttachments.length" class="agent-attachments">
            <div
              v-for="att in pendingAttachments"
              :key="att.uid"
              class="agent-attachment-chip"
              :class="{ 'is-image': att.kind === 'image' }"
            >
              <img v-if="att.kind === 'image'" :src="att.previewUrl" :alt="att.name" />
              <span v-else class="agent-file-badge">表</span>
              <span class="agent-attachment-name" :title="att.name">{{ att.name }}</span>
              <button
                type="button"
                class="agent-attachment-remove"
                title="移除附件"
                @click="removePendingAttachment(att.uid)"
              >×</button>
            </div>
          </div>
          <div class="agent-input-row">
            <input
              ref="fileInputRef"
              class="agent-file-input"
              type="file"
              multiple
              accept="image/png,image/jpeg,image/webp,image/gif,.xlsx,.csv"
              @change="onFilesPicked"
            />
            <button
              type="button"
              class="agent-attach-btn"
              :disabled="attachDisabled"
              title="上传图片或表格（PNG/JPG/WEBP/GIF、XLSX/CSV）"
              @click="pickFiles"
            >
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path
                  d="M16.5 6.5v7.25a4.5 4.5 0 0 1-9 0V5.75a3.25 3.25 0 0 1 6.5 0v7.5a1.75 1.75 0 0 1-3.5 0V7"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.8"
                  stroke-linecap="round"
                />
              </svg>
            </button>
            <el-input
              v-model="input"
              type="textarea"
              :rows="2"
              resize="none"
              maxlength="4000"
              :placeholder="disabled ? 'AI 助手暂不可用，请先完成配置' : '输入问题，可上传图片或表格；Enter 发送，Shift + Enter 换行'"
              :disabled="disabled || loading"
              @keydown="onKeydown"
            />
            <el-button
              type="primary"
              :loading="loading"
              :disabled="!canSend"
              @click="send()"
            >发送</el-button>
          </div>
        </footer>
      </section>
    </transition>

    <button
      v-if="!open"
      type="button"
      class="agent-fab"
      title="打开 AI 助手"
      aria-label="打开 AI 助手"
      @click="openChat"
    >
      <span class="agent-fab-ring"></span>
      <span class="agent-fab-body">
        <svg viewBox="0 0 64 64" aria-hidden="true">
          <defs>
            <linearGradient id="agentHeadGradFab" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#8ff0ff" />
              <stop offset="100%" stop-color="#5c7cff" />
            </linearGradient>
          </defs>
          <line x1="32" y1="5" x2="32" y2="15" stroke="#a9f6ff" stroke-width="3" stroke-linecap="round" />
          <circle cx="32" cy="5" r="3.2" fill="#ddffff" />
          <rect x="11" y="15" width="42" height="29" rx="13" fill="url(#agentHeadGradFab)" />
          <rect x="17" y="23" width="30" height="15" rx="7.5" fill="#081733" />
          <circle cx="25" cy="30.5" r="3.4" fill="#93f7ff" />
          <circle cx="39" cy="30.5" r="3.4" fill="#93f7ff" />
          <path d="M19 50h26c1.7 0 3 1.3 3 3v1H16v-1c0-1.7 1.3-3 3-3Z" fill="#d7ecff" />
          <rect x="6" y="26" width="5" height="12" rx="2.5" fill="#8fe9ff" />
          <rect x="53" y="26" width="5" height="12" rx="2.5" fill="#8fe9ff" />
        </svg>
      </span>
      <span class="agent-fab-label">AI 助手</span>
    </button>
  </div>
</template>

<style scoped>
.agent-root {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 2200;
  font-family: inherit;
}

.agent-fab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px 6px 6px;
  border: 1px solid rgba(125, 211, 252, 0.55);
  border-radius: 999px;
  background: linear-gradient(135deg, #0b1c3f 0%, #16306b 55%, #1d4ed8 100%);
  color: #e6f6ff;
  cursor: pointer;
  box-shadow: 0 12px 30px rgba(15, 43, 110, 0.38), 0 0 0 1px rgba(255, 255, 255, 0.06) inset;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.agent-fab:hover {
  transform: translateY(-2px);
  box-shadow: 0 16px 34px rgba(15, 43, 110, 0.48);
}

.agent-fab-ring {
  position: absolute;
  inset: -4px;
  border-radius: 999px;
  border: 1px solid rgba(103, 232, 249, 0.55);
  animation: agent-pulse 2.4s ease-out infinite;
  pointer-events: none;
}

.agent-fab-body {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: radial-gradient(circle at 30% 25%, #1d3f8f, #07142e 75%);
  box-shadow: 0 0 16px rgba(103, 232, 249, 0.5) inset;
}

.agent-fab-body svg {
  width: 36px;
  height: 36px;
  animation: agent-float 3.2s ease-in-out infinite;
}

.agent-fab-label {
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.agent-panel {
  width: 410px;
  max-width: calc(100vw - 32px);
  height: min(640px, calc(100vh - 120px));
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: 20px;
  border: 1px solid rgba(125, 211, 252, 0.35);
  background: #f8fbff;
  box-shadow: 0 24px 60px rgba(10, 32, 84, 0.35);
}

.agent-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  background: linear-gradient(135deg, #081b3f 0%, #10306a 60%, #1d4ed8 100%);
  color: #ecf8ff;
}

.agent-header-main {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.agent-header-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.agent-header-text strong {
  font-size: 15px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.agent-header-text small {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 2px;
  font-size: 11px;
  color: #9fd7ff;
}

.agent-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #4ade80;
  box-shadow: 0 0 8px #4ade80;
}

.agent-dot.is-off {
  background: #94a3b8;
  box-shadow: none;
}

.agent-avatar {
  display: inline-grid;
  place-items: center;
  flex: none;
  border-radius: 50%;
  background: radial-gradient(circle at 30% 25%, #1b3f8f, #06122b 75%);
  box-shadow: 0 0 12px rgba(103, 232, 249, 0.35) inset;
}

.agent-avatar--sm {
  width: 38px;
  height: 38px;
  border: 1px solid rgba(148, 233, 255, 0.45);
}

.agent-avatar--sm svg {
  width: 30px;
  height: 30px;
}

.agent-avatar--xs {
  width: 26px;
  height: 26px;
  margin-top: 2px;
}

.agent-avatar--xs svg {
  width: 22px;
  height: 22px;
}

.agent-header-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.agent-icon-btn {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(148, 233, 255, 0.28);
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.08);
  color: #d9f3ff;
  cursor: pointer;
  transition: background 0.18s ease;
}

.agent-icon-btn:hover {
  background: rgba(255, 255, 255, 0.18);
}

.agent-icon-btn svg {
  width: 16px;
  height: 16px;
}

.agent-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 14px;
  font-size: 12px;
  color: #475569;
  background: #eef2f7;
  border-bottom: 1px solid #e2e8f0;
}

.agent-banner--warn {
  color: #92400e;
  background: #fff7e6;
  border-bottom-color: #fde3b0;
}

.agent-link {
  border: none;
  background: none;
  padding: 0;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}

.agent-body {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  background:
    radial-gradient(circle at 100% 0%, rgba(96, 165, 250, 0.12), transparent 42%),
    #f7faff;
}

.agent-msg {
  display: flex;
  gap: 8px;
  align-items: flex-start;
}

.agent-msg--user {
  justify-content: flex-end;
}

.agent-msg-main {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-width: 86%;
  min-width: 0;
}

.agent-msg--assistant .agent-msg-main {
  max-width: calc(100% - 34px);
}

.agent-bubble {
  padding: 9px 12px;
  border-radius: 14px;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

.agent-msg--assistant .agent-bubble {
  border: 1px solid #dbe7f7;
  background: #ffffff;
  color: #1e293b;
  border-top-left-radius: 6px;
  box-shadow: 0 4px 16px rgba(30, 64, 175, 0.06);
}

.agent-msg--user .agent-bubble {
  background: linear-gradient(135deg, #2563eb, #3b82f6);
  color: #ffffff;
  border-top-right-radius: 6px;
  box-shadow: 0 6px 16px rgba(37, 99, 235, 0.25);
}

.agent-bubble.is-error {
  border-color: #fecaca;
  background: #fef2f2;
  color: #b91c1c;
}

.agent-typing {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  height: 18px;
}

.agent-typing i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #60a5fa;
  animation: agent-bounce 1.2s ease-in-out infinite;
}

.agent-typing i:nth-child(2) {
  animation-delay: 0.15s;
}

.agent-typing i:nth-child(3) {
  animation-delay: 0.3s;
}

.agent-preview {
  border: 1px solid #cfe0f7;
  border-radius: 14px;
  background: #ffffff;
  padding: 10px 12px;
  box-shadow: 0 6px 18px rgba(30, 64, 175, 0.07);
}

.agent-preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.agent-preview-heading {
  min-width: 0;
}

.agent-preview-heading strong {
  font-size: 13px;
  color: #17243b;
}

.agent-preview-heading p {
  margin: 3px 0 0;
  font-size: 12px;
  color: #64748b;
}

.agent-preview-status {
  flex: none;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  background: #e0f2fe;
  color: #0369a1;
}

.agent-preview-status.is-executed {
  background: #dcfce7;
  color: #15803d;
}

.agent-preview-status.is-cancelled,
.agent-preview-status.is-expired {
  background: #f1f5f9;
  color: #64748b;
}

.agent-upload { display: grid; gap: 6px; font-size: 12px; margin-top: 8px; }
.agent-upload input { max-width: 100%; }
.agent-fields {
  margin-top: 10px;
  max-height: 240px;
  overflow: auto;
  font-size: 12px;
}
.agent-fields > div {
  display: grid;
  grid-template-columns: minmax(70px, 36%) 1fr;
  gap: 8px;
  border-top: 1px solid #dce6f1;
  padding: 5px 0;
  overflow-wrap: anywhere;
}
.agent-fields strong { font-weight: 600; white-space: pre-wrap; }
.agent-preview-items {
  list-style: none;
  margin: 10px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.agent-preview-items li {
  padding: 8px 10px;
  border-radius: 10px;
  background: #f8fbff;
  border: 1px solid #e5eefb;
}

.agent-preview-items li.is-blocked {
  background: #fff8f1;
  border-color: #fde1c3;
}

.agent-preview-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.agent-preview-label {
  font-size: 12px;
  font-weight: 600;
  color: #1e293b;
  min-width: 0;
  word-break: break-word;
}

.agent-preview-change {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: none;
}

.agent-pill {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  background: #eef2f7;
  color: #475569;
}

.agent-pill--after {
  background: #dbeafe;
  color: #1d4ed8;
}

.agent-arrow {
  font-size: 11px;
  color: #94a3b8;
}

.agent-preview-reason {
  margin: 6px 0 0;
  font-size: 11px;
  color: #b45309;
}

.agent-preview-result {
  margin: 6px 0 0;
  font-size: 11px;
  color: #15803d;
}

.agent-preview-result.is-fail {
  color: #b91c1c;
}

.agent-preview-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 10px;
}

.agent-btn {
  padding: 5px 12px;
  border-radius: 9px;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.agent-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.agent-btn--ghost {
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #475569;
}

.agent-btn--primary {
  border: none;
  background: linear-gradient(135deg, #2563eb, #1d4ed8);
  color: #ffffff;
  box-shadow: 0 6px 14px rgba(37, 99, 235, 0.25);
}

.agent-quick {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px 12px 0;
  background: #f8fbff;
  border-top: 1px solid #e8eff9;
}

.agent-chip {
  padding: 4px 10px;
  border: 1px solid #bfdbfe;
  border-radius: 999px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 11px;
  cursor: pointer;
  transition: background 0.18s ease;
}

.agent-chip:hover {
  background: #dbeafe;
}

.agent-msg-attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  justify-content: flex-end;
}

.agent-msg-image {
  width: 120px;
  max-height: 120px;
  object-fit: cover;
  border-radius: 12px;
  border: 1px solid #dbe7f7;
  box-shadow: 0 4px 12px rgba(30, 64, 175, 0.12);
  background: #ffffff;
}

.agent-msg-file {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 220px;
  padding: 6px 10px;
  border: 1px solid #cfe0f7;
  border-radius: 10px;
  background: #ffffff;
  color: #1e293b;
  font-size: 12px;
}

.agent-msg-file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.agent-file-badge {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: linear-gradient(135deg, #dbeafe, #bfdbfe);
  color: #1d4ed8;
  font-size: 11px;
  font-weight: 700;
}

.agent-composer {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px 12px 12px;
  background: #f8fbff;
}

.agent-attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.agent-attachment-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  padding: 4px 6px 4px 8px;
  border: 1px solid #cbdff8;
  border-radius: 10px;
  background: #ffffff;
  color: #334155;
  font-size: 12px;
}

.agent-attachment-chip.is-image {
  padding-left: 4px;
}

.agent-attachment-chip img {
  width: 26px;
  height: 26px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
}

.agent-attachment-name {
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.agent-attachment-remove {
  width: 18px;
  height: 18px;
  display: grid;
  place-items: center;
  border: none;
  border-radius: 50%;
  background: #eef2f7;
  color: #64748b;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
}

.agent-attachment-remove:hover {
  background: #fee2e2;
  color: #b91c1c;
}

.agent-input-row {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

.agent-file-input {
  display: none;
}

.agent-attach-btn {
  flex: none;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border: 1px solid #cbdff8;
  border-radius: 12px;
  background: #ffffff;
  color: #2563eb;
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease;
}

.agent-attach-btn:hover:not(:disabled) {
  background: #eff6ff;
  border-color: #93c5fd;
}

.agent-attach-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.agent-attach-btn svg {
  width: 19px;
  height: 19px;
}

.agent-input-row :deep(.el-textarea__inner) {
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.5;
  box-shadow: 0 0 0 1px #dbe7f7 inset;
}

.agent-input-row :deep(.el-button) {
  height: 40px;
  border-radius: 12px;
  font-weight: 700;
}

.agent-pop-enter-active,
.agent-pop-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
  transform-origin: bottom right;
}

.agent-pop-enter-from,
.agent-pop-leave-to {
  opacity: 0;
  transform: translateY(10px) scale(0.96);
}

@keyframes agent-pulse {
  0% {
    transform: scale(1);
    opacity: 0.75;
  }
  100% {
    transform: scale(1.35);
    opacity: 0;
  }
}

@keyframes agent-float {
  0%, 100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-2px);
  }
}

@keyframes agent-bounce {
  0%, 60%, 100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  30% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

@media (max-width: 640px) {
  .agent-root {
    right: 14px;
    bottom: 14px;
  }

  .agent-panel {
    width: calc(100vw - 20px);
    height: min(72vh, 620px);
  }

  .agent-fab-label {
    display: none;
  }

  .agent-fab {
    padding: 5px;
  }
}
</style>
