<script setup>
import { onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElOption,
  ElSelect,
  ElSwitch,
} from 'element-plus'
import { agentApi } from '../api'

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const formRef = ref()
const meta = reactive({
  hasApiKey: false,
  apiKeyMasked: '',
  updatedAt: '',
})

const form = reactive({
  name: '',
  provider: 'openai-compatible',
  baseUrl: '',
  apiKey: '',
  model: '',
  systemPrompt: '',
  temperature: 0.2,
  maxTokens: 2048,
  maxToolRounds: 6,
  enabled: true,
  welcomeMessage: '',
})

const rules = {
  name: [{ required: true, whitespace: true, message: '请输入 Agent 名称', trigger: 'blur' }],
  baseUrl: [{ required: true, whitespace: true, message: '请输入接口地址 Base URL', trigger: 'blur' }],
  model: [{ required: true, whitespace: true, message: '请输入模型名称', trigger: 'blur' }],
}

async function loadConfig() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await agentApi.config()
    meta.hasApiKey = Boolean(data.hasApiKey)
    meta.apiKeyMasked = data.apiKeyMasked || ''
    meta.updatedAt = data.updatedAt || ''
    Object.assign(form, {
      name: data.name || '',
      provider: data.provider || 'openai-compatible',
      baseUrl: data.baseUrl || '',
      apiKey: '',
      model: data.model || '',
      systemPrompt: data.systemPrompt || '',
      temperature: data.temperature ?? 0.2,
      maxTokens: data.maxTokens ?? 2048,
      maxToolRounds: data.maxToolRounds ?? 6,
      enabled: data.enabled !== false,
      welcomeMessage: data.welcomeMessage || '',
    })
  } catch (error) {
    loadError.value = error.message || 'Agent 配置加载失败'
  } finally {
    loading.value = false
  }
}

async function saveConfig() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      provider: form.provider || 'openai-compatible',
      baseUrl: form.baseUrl.trim(),
      apiKey: form.apiKey.trim(),
      model: form.model.trim(),
      systemPrompt: form.systemPrompt?.trim() || '',
      temperature: form.temperature,
      maxTokens: form.maxTokens,
      maxToolRounds: form.maxToolRounds,
      enabled: form.enabled,
      welcomeMessage: form.welcomeMessage?.trim() || '',
    }
    const saved = await agentApi.saveConfig(payload)
    meta.hasApiKey = Boolean(saved.hasApiKey)
    meta.apiKeyMasked = saved.apiKeyMasked || ''
    meta.updatedAt = saved.updatedAt || ''
    form.apiKey = ''
    ElMessage.success('Agent 配置已保存')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="page-stack agent-config-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">AI AGENT</p>
        <h1>AI 助手配置</h1>
        <p class="page-description">
          在「角色管理 → 配置菜单」开放业务子菜单，再到「角色管理 → AI 权限」分配可用操作。AI 将向所选模型发送相关业务数据，写入前需要确认。
        </p>
      </div>
      <div class="heading-actions">
        <el-button :loading="loading" @click="loadConfig">重新加载</el-button>
        <el-button type="primary" :loading="saving" :disabled="loading || Boolean(loadError)" @click="saveConfig">
          保存配置
        </el-button>
      </div>
    </header>

    <el-alert
      v-if="loadError"
      type="error"
      :closable="false"
      show-icon
      :title="loadError"
    />

    <el-card v-else class="surface-card config-card" shadow="never">
      <div class="card-head">
        <div>
          <strong>{{ form.name || 'Yifan 智能助手' }}</strong>
          <span class="card-sub">
            模型：{{ form.model || '未设置' }} · API Key：{{ meta.hasApiKey ? `已配置（${meta.apiKeyMasked}）` : '未配置' }}
            <template v-if="meta.updatedAt"> · 最近保存：{{ String(meta.updatedAt).replace('T', ' ') }}</template>
          </span>
        </div>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="config-form">
        <div class="form-grid form-grid--2">
          <el-form-item label="Agent 名称" prop="name">
            <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="例如：Yifan 智能助手" />
          </el-form-item>
          <el-form-item label="启用状态">
            <div class="switch-row">
              <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
              <span class="field-hint">停用后前端小人入口将提示不可对话</span>
            </div>
          </el-form-item>
        </div>

        <div class="form-grid form-grid--2">
          <el-form-item label="模型提供商类型" prop="provider">
            <el-select v-model="form.provider" class="full-width">
              <el-option label="OpenAI 兼容接口（openai-compatible）" value="openai-compatible" />
            </el-select>
          </el-form-item>
          <el-form-item label="模型名称" prop="model">
            <el-input v-model="form.model" maxlength="120" placeholder="例如：deepseek-chat / gpt-4o-mini" />
            <span class="field-hint">上传图片需要模型支持视觉（多模态），如 gpt-4o、qwen-vl-max、glm-4v 等；纯文本模型可正常解析表格附件。</span>
          </el-form-item>
        </div>

        <div class="form-grid form-grid--2">
          <el-form-item label="接口地址 Base URL" prop="baseUrl">
            <el-input v-model="form.baseUrl" maxlength="255" placeholder="例如：https://api.deepseek.com/v1" />
          </el-form-item>
          <el-form-item label="API Key" prop="apiKey">
            <el-input
              v-model="form.apiKey"
              type="password"
              show-password
              maxlength="500"
              autocomplete="new-password"
              :placeholder="meta.hasApiKey ? `已配置（${meta.apiKeyMasked}），留空表示不修改` : '请输入模型 API Key'"
            />
            <span class="field-hint">API Key 仅保存在服务端，页面回显为脱敏掩码；留空保存不会覆盖原 Key。</span>
          </el-form-item>
        </div>

        <div class="form-grid form-grid--3">
          <el-form-item label="采样温度 Temperature">
            <el-input-number
              v-model="form.temperature"
              :min="0"
              :max="2"
              :step="0.1"
              :precision="1"
              controls-position="right"
              class="full-width"
            />
          </el-form-item>
          <el-form-item label="最大输出 Token">
            <el-input-number
              v-model="form.maxTokens"
              :min="128"
              :max="32768"
              :step="128"
              controls-position="right"
              class="full-width"
            />
          </el-form-item>
          <el-form-item label="最大工具调用轮数">
            <el-input-number
              v-model="form.maxToolRounds"
              :min="1"
              :max="12"
              :step="1"
              controls-position="right"
              class="full-width"
            />
          </el-form-item>
        </div>

        <el-form-item label="欢迎语">
          <el-input
            v-model="form.welcomeMessage"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="打开 AI 助手对话框时展示的欢迎语"
          />
        </el-form-item>

        <el-form-item label="系统提示词">
          <el-input
            v-model="form.systemPrompt"
            type="textarea"
            :rows="11"
            maxlength="8000"
            show-word-limit
            placeholder="描述 AI 助手的角色、工具使用规则与安全边界"
          />
        </el-form-item>
      </el-form>
    </el-card>
  </section>
</template>

<style scoped>
.agent-config-page {
  min-height: 0;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.page-heading h1 {
  margin: 0;
  color: #17243b;
  font-size: 26px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #4b5fc0;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.page-description {
  margin: 8px 0 0;
  max-width: 760px;
  color: #5c6675;
  font-size: 13px;
  line-height: 1.7;
}

.heading-actions {
  display: flex;
  gap: 10px;
}

.surface-card {
  border: 1px solid #e8edf5;
  border-radius: 16px;
}

.config-card {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
}

.config-card :deep(.el-card__body) {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  padding: 18px 20px;
}

.card-head {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 16px;
  margin-bottom: 18px;
  border-bottom: 1px solid #edf2f9;
}

.config-form {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 6px;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
}

.card-head strong {
  display: block;
  color: #17243b;
  font-size: 15px;
}

.card-sub {
  display: block;
  margin-top: 4px;
  color: #5b6779;
  font-size: 12.5px;
  line-height: 1.5;
}

.form-grid {
  display: grid;
  gap: 0 18px;
}

.form-grid--2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.form-grid--3 {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.full-width {
  width: 100%;
}

.switch-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  min-height: 32px;
}

.field-hint {
  display: block;
  margin-top: 4px;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
}

@media (max-width: 900px) {
  .form-grid--2,
  .form-grid--3 {
    grid-template-columns: 1fr;
  }
}
</style>
