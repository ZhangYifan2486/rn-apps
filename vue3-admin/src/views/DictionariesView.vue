<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElCard,
  ElDialog,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElRadioButton,
  ElRadioGroup,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { dictApi } from '../api'

const TIME_KEYS = ['work_start_time', 'work_end_time']
const VALUE_TYPE_OPTIONS = [
  { value: 'TEXT', label: '文本', tagType: 'info' },
  { value: 'OBJECT', label: '对象', tagType: 'warning' },
  { value: 'ARRAY', label: '数组', tagType: 'success' },
]

const records = ref([])
const current = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const searchKeyword = ref('')

const editOpen = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive({
  dictKey: '',
  dictValue: '',
  valueType: 'TEXT',
  label: '',
  remark: '',
})
const arrayItems = ref([''])
const objectFields = ref([])

const formRules = {
  dictKey: [{ required: true, whitespace: true, message: '请输入字典键', trigger: 'blur' }],
  label: [{ required: true, whitespace: true, message: '请输入显示名称', trigger: 'blur' }],
}

const dialogHelp = computed(() => {
  if (isTimeKey(form.dictKey.trim())) {
    return '时间类字典（work_start_time / work_end_time）仅支持文本类型，字典值需为 HH:mm 格式，如 08:00、17:00；保存后员工状态立即按新时间计算。'
  }
  return '字典值支持三种类型：文本（普通字符串）、对象（键值对，可再嵌套一层子对象）、数组（多项值，如待办分类 todo_category）。'
})

function isTimeKey(dictKey) {
  return TIME_KEYS.includes(dictKey)
}

function valueTypeMeta(valueType) {
  return VALUE_TYPE_OPTIONS.find((option) => option.value === valueType)
    || VALUE_TYPE_OPTIONS[0]
}

function parseJson(text) {
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

function effectiveValueType() {
  return isTimeKey(form.dictKey.trim()) ? 'TEXT' : form.valueType
}

function resetArrayItems() {
  arrayItems.value = ['']
}

function resetObjectFields() {
  objectFields.value = []
}

function addArrayItem() {
  arrayItems.value.push('')
}

function removeArrayItem(index) {
  arrayItems.value.splice(index, 1)
  if (!arrayItems.value.length) arrayItems.value.push('')
}

function addObjectField() {
  objectFields.value.push({ key: '', value: '', nested: false, children: [] })
}

function removeObjectField(index) {
  objectFields.value.splice(index, 1)
}

function toggleNested(field) {
  field.nested = !field.nested
  if (field.nested && !field.children.length) {
    field.children.push({ key: '', value: '' })
  }
}

function addChildField(field) {
  field.children.push({ key: '', value: '' })
}

function removeChildField(field, index) {
  if (field.children.length <= 1) return
  field.children.splice(index, 1)
}

function handleValueTypeChange(type) {
  if (type === 'ARRAY' && !arrayItems.value.length) resetArrayItems()
  if (type === 'OBJECT' && !objectFields.value.length) addObjectField()
}

function buildDictValue() {
  const type = effectiveValueType()
  if (type === 'ARRAY') {
    const items = arrayItems.value
      .map((item) => String(item ?? '').trim())
      .filter(Boolean)
    if (!items.length) {
      return { value: '', error: '请至少填写一项数组内容' }
    }
    return { value: JSON.stringify(items), error: '' }
  }
  if (type === 'OBJECT') {
    const result = {}
    for (const field of objectFields.value) {
      const key = String(field.key || '').trim()
      if (!key) continue
      if (Object.prototype.hasOwnProperty.call(result, key)) {
        return { value: '', error: `对象字段名重复：${key}` }
      }
      if (field.nested) {
        const sub = {}
        for (const child of field.children) {
          const childKey = String(child.key || '').trim()
          if (!childKey) continue
          if (Object.prototype.hasOwnProperty.call(sub, childKey)) {
            return { value: '', error: `子对象字段名重复：${key}.${childKey}` }
          }
          sub[childKey] = child.value
        }
        if (!Object.keys(sub).length) {
          return { value: '', error: `嵌套对象「${key}」至少填写一个子字段` }
        }
        result[key] = sub
      } else {
        result[key] = field.value
      }
    }
    if (!Object.keys(result).length) {
      return { value: '', error: '请至少填写一个对象字段' }
    }
    return { value: JSON.stringify(result), error: '' }
  }
  const value = form.dictValue.trim()
  if (!value) {
    return { value: '', error: '请输入字典值' }
  }
  return { value, error: '' }
}

async function loadPage(page = current.value) {
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await dictApi.page({
      current: page,
      size: pageSize,
      keyword: searchKeyword.value.trim() || undefined,
    })
    records.value = result?.records || []
    current.value = Number(result?.current || page)
    total.value = Number(result?.total || 0)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetSearch() {
  searchKeyword.value = ''
  loadPage(1)
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    dictKey: '',
    dictValue: '',
    valueType: 'TEXT',
    label: '',
    remark: '',
  })
  resetArrayItems()
  resetObjectFields()
  errorMessage.value = ''
  editOpen.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    dictKey: row.dictKey || '',
    dictValue: row.dictValue || '',
    valueType: row.valueType || 'TEXT',
    label: row.label || '',
    remark: row.remark || '',
  })
  resetArrayItems()
  resetObjectFields()
  if (form.valueType === 'ARRAY') {
    const parsed = parseJson(row.dictValue || '')
    if (Array.isArray(parsed) && parsed.length) {
      arrayItems.value = parsed.map((item) => (item == null ? '' : String(item)))
    } else {
      form.valueType = 'TEXT'
    }
  } else if (form.valueType === 'OBJECT') {
    const parsed = parseJson(row.dictValue || '')
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed) && Object.keys(parsed).length) {
      objectFields.value = Object.entries(parsed).map(([key, value]) => {
        if (value && typeof value === 'object' && !Array.isArray(value)) {
          return {
            key,
            value: '',
            nested: true,
            children: Object.entries(value).map(([childKey, childValue]) => ({
              key: childKey,
              value: childValue == null ? '' : String(childValue),
            })),
          }
        }
        return {
          key,
          value: typeof value === 'object' && value !== null ? JSON.stringify(value) : (value == null ? '' : String(value)),
          nested: false,
          children: [],
        }
      })
    } else {
      form.valueType = 'TEXT'
    }
  }
  errorMessage.value = ''
  editOpen.value = true
}

async function saveRecord() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  const valueType = effectiveValueType()
  const built = buildDictValue()
  if (built.error) {
    ElMessage.warning(built.error)
    return
  }
  saving.value = true
  errorMessage.value = ''
  try {
    const payload = {
      dictKey: form.dictKey.trim(),
      dictValue: built.value,
      valueType,
      label: form.label.trim(),
      remark: form.remark.trim() || null,
    }
    if (editingId.value) {
      await dictApi.update(editingId.value, payload)
      ElMessage.success('字典项已更新')
    } else {
      await dictApi.create(payload)
      ElMessage.success('字典项已新增')
    }
    editOpen.value = false
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
    ElMessage.error(error.message || '字典项保存失败')
  } finally {
    saving.value = false
  }
}

async function deleteRecord(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除字典项“${row.label || row.dictKey}”吗？删除后相关功能将回退到默认配置。`,
      '删除字典项',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  errorMessage.value = ''
  try {
    await dictApi.delete(row.id)
    ElMessage.success('字典项已删除')
    if (records.value.length === 1 && current.value > 1) {
      current.value -= 1
    }
    await loadPage(current.value)
  } catch (error) {
    errorMessage.value = error.message
  }
}

onMounted(() => loadPage(1))
</script>

<template>
  <section class="page-section">
    <div class="page-heading">
      <div>
        <span class="eyebrow">SYSTEM DICTIONARY</span>
        <h1>字典管理</h1>
        <p>维护系统级字典配置，管理员与 leader 角色可编辑。员工状态计算实时读取“上班时间 / 下班时间”字典值；字典值支持文本、对象（可嵌套一层子对象）与数组。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增字典项</el-button>
    </div>

    <div class="stats-row">
      <el-card shadow="never" class="mini-stat"><span>字典项总数</span><strong>{{ total }}</strong></el-card>
      <el-card shadow="never" class="mini-stat"><span>当前页字典项</span><strong>{{ records.length }}</strong></el-card>
      <el-card shadow="never" class="mini-stat mini-stat-note"><span>状态时间</span><strong>字典实时生效</strong></el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel-toolbar">
        <div>
          <h2>字典列表</h2>
          <p>常用字典键：work_start_time（上班时间）、work_end_time（下班时间）、todo_category（待办分类，数组形式）。</p>
        </div>
        <div class="inline-search">
          <el-input v-model="searchKeyword" clearable placeholder="字典键 / 名称 / 值" @keyup.enter="loadPage(1)" />
          <el-button type="primary" plain @click="loadPage(1)">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </div>
      </div>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        show-icon
        :closable="false"
        class="nfc-alert"
      />

      <div class="table-wrap">
        <el-table height="100%" :data="records" row-key="id" stripe v-loading="loading">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="dictKey" label="字典键" min-width="160">
            <template #default="{ row }">
              <span>{{ row.dictKey }}</span>
              <el-tag v-if="isTimeKey(row.dictKey)" size="small" type="warning" class="dict-tag">时间</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="值类型" width="96">
            <template #default="{ row }">
              <el-tag size="small" :type="valueTypeMeta(row.valueType).tagType" effect="light">
                {{ valueTypeMeta(row.valueType).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="label" label="显示名称" min-width="120" />
          <el-table-column prop="dictValue" label="字典值" min-width="220">
            <template #default="{ row }">
              <span class="dict-value">{{ row.dictValue }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="200">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="deleteRecord(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无字典数据" />
          </template>
        </el-table>
      </div>

      <el-pagination
        v-model:current-page="current"
        class="role-pagination"
        background
        layout="total, prev, pager, next"
        :page-size="pageSize"
        :total="total"
        :disabled="loading"
        @current-change="loadPage"
      />
    </el-card>

    <el-dialog v-model="editOpen" :title="editingId ? '编辑字典项' : '新增字典项'" width="min(760px, 94vw)" destroy-on-close>
      <el-alert
        :title="dialogHelp"
        type="info"
        :closable="false"
        class="nfc-dialog-help"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-position="top">
        <div class="form-grid">
          <el-form-item label="字典键" prop="dictKey">
            <el-input v-model="form.dictKey" maxlength="100" :disabled="Boolean(editingId)" placeholder="如 work_start_time / todo_category" />
          </el-form-item>
          <el-form-item label="显示名称" prop="label">
            <el-input v-model="form.label" maxlength="100" placeholder="如 上班时间 / 待办分类" />
          </el-form-item>
          <el-form-item label="值类型" class="employee-form-span">
            <el-radio-group
              v-model="form.valueType"
              :disabled="isTimeKey(form.dictKey.trim())"
              @change="handleValueTypeChange"
            >
              <el-radio-button
                v-for="option in VALUE_TYPE_OPTIONS"
                :key="option.value"
                :value="option.value"
              >{{ option.label }}</el-radio-button>
            </el-radio-group>
            <p class="dict-type-help">
              文本：普通字符串；对象：键值对（可再嵌套一层子对象）；数组：多项值（如待办分类）。时间类字典仅支持文本。
            </p>
          </el-form-item>

          <el-form-item
            v-if="effectiveValueType() === 'TEXT'"
            label="字典值"
            class="employee-form-span"
            required
          >
            <el-input
              v-model="form.dictValue"
              :maxlength="isTimeKey(form.dictKey.trim()) ? 5 : 1000"
              :placeholder="isTimeKey(form.dictKey.trim()) ? 'HH:mm 格式，如 08:00' : '字典值'"
            />
          </el-form-item>

          <el-form-item
            v-else-if="effectiveValueType() === 'ARRAY'"
            label="数组内容"
            class="employee-form-span"
            required
          >
            <div class="dict-array-editor">
              <div v-for="(_, index) in arrayItems" :key="index" class="dict-array-row">
                <span class="dict-array-index">{{ index + 1 }}</span>
                <el-input
                  v-model="arrayItems[index]"
                  maxlength="200"
                  placeholder="请输入数组项，如 日常工作"
                  @keyup.enter="addArrayItem"
                />
                <el-button link type="danger" @click="removeArrayItem(index)">删除</el-button>
              </div>
              <div>
                <el-button size="small" plain type="primary" @click="addArrayItem">添加一项</el-button>
              </div>
            </div>
            <p class="dict-type-help">保存后按 JSON 数组形式存储，例如 ["日常工作","采购","招聘"]。</p>
          </el-form-item>

          <el-form-item v-else label="对象内容" class="employee-form-span" required>
            <div class="dict-object-editor">
              <div v-for="(field, index) in objectFields" :key="index" class="dict-object-block">
                <div class="dict-object-row">
                  <el-input v-model="field.key" maxlength="100" placeholder="字段名，如 theme" />
                  <el-input
                    v-if="!field.nested"
                    v-model="field.value"
                    maxlength="500"
                    placeholder="字段值，如 blue"
                  />
                  <span v-else class="dict-nested-hint">子对象（一层）</span>
                  <el-button link type="primary" @click="toggleNested(field)">
                    {{ field.nested ? '改为普通值' : '嵌套子对象' }}
                  </el-button>
                  <el-button link type="danger" @click="removeObjectField(index)">删除</el-button>
                </div>
                <div v-if="field.nested" class="dict-object-children">
                  <div
                    v-for="(child, childIndex) in field.children"
                    :key="childIndex"
                    class="dict-object-row"
                  >
                    <el-input v-model="child.key" maxlength="100" placeholder="子字段名" />
                    <el-input v-model="child.value" maxlength="500" placeholder="子字段值" />
                    <el-button
                      link
                      type="danger"
                      :disabled="field.children.length <= 1"
                      @click="removeChildField(field, childIndex)"
                    >删除</el-button>
                  </div>
                  <div>
                    <el-button size="small" plain type="primary" @click="addChildField(field)">添加子字段</el-button>
                  </div>
                </div>
              </div>
              <div>
                <el-button size="small" plain type="primary" @click="addObjectField">添加字段</el-button>
              </div>
            </div>
            <p class="dict-type-help">对象字段值可为文本，或再嵌套一层子对象（子对象内仅填写简单值）。</p>
          </el-form-item>

          <el-form-item label="备注" class="employee-form-span">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRecord">{{ editingId ? '保存字典项' : '新增字典项' }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.dict-tag {
  margin-left: 6px;
}

.dict-value {
  color: #334155;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  word-break: break-all;
}

.dict-type-help {
  width: 100%;
  margin: 6px 0 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
}

.dict-array-editor,
.dict-object-editor {
  display: grid;
  gap: 8px;
  width: 100%;
}

.dict-array-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dict-array-index {
  flex: 0 0 22px;
  color: #94a3b8;
  font-size: 12px;
  text-align: right;
}

.dict-object-block {
  display: grid;
  gap: 8px;
  padding: 10px;
  border: 1px solid #e6ecf4;
  border-radius: 10px;
  background: #fafcff;
}

.dict-object-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dict-object-row > .el-input {
  flex: 1 1 0;
}

.dict-nested-hint {
  flex: 1 1 0;
  color: #64748b;
  font-size: 12px;
}

.dict-object-children {
  display: grid;
  gap: 8px;
  margin-left: 16px;
  padding-left: 12px;
  border-left: 2px solid #dbe6f5;
}
</style>
