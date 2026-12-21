/**
 * 表单校验工具
 */

// 车牌省份简称
const PROVINCE = '[京津沪渝冀豫云辽黑湘皖鲁新苏浙赣鄂桂甘晋蒙陕吉闽贵粤青藏川宁琼使领]'
// 普通车牌（7 位）
const CAR_NORMAL = new RegExp(`^${PROVINCE}[A-HJ-NP-Z][A-HJ-NP-Z0-9]{4}[A-HJ-NP-Z0-9挂学警港澳]$`)
// 新能源车牌（8 位）
const CAR_NEW_ENERGY = new RegExp(`^${PROVINCE}[A-HJ-NP-Z](([0-9]{5}[DF])|([DF][A-HJ-NP-Z0-9][0-9]{4}))$`)

// 常用正则
export const patterns = {
  phone: /^1[3-9]\d{9}$/,
  idCard: /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[\dXx]$/,
}

export const isPhone = (value) => patterns.phone.test(String(value || '').trim())

export const isIdCard = (value) => patterns.idCard.test(String(value || '').trim())

/**
 * 车牌号校验：同时支持普通车牌与新能源车牌
 */
export const isCarNumber = (value) => {
  const plate = String(value || '').trim().toUpperCase()
  if (!plate) return false
  return CAR_NORMAL.test(plate) || CAR_NEW_ENERGY.test(plate)
}

/**
 * 手机号脱敏：138****8888
 */
export const maskPhone = (value) => {
  const phone = String(value || '')
  return /^\d{11}$/.test(phone) ? phone.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2') : phone
}

export const isEmpty = (value) =>
  value === undefined || value === null || String(value).trim() === ''

/**
 * 校验表单
 * @param {object} model 表单数据
 * @param {Array<{field:string,label:string,required?:boolean,validator?:(v:any)=>boolean,message?:string}>} rules
 * @returns {{valid:boolean, message:string, field:string}}
 */
export function validateModel(model, rules) {
  for (let i = 0; i < rules.length; i += 1) {
    const rule = rules[i]
    const value = model[rule.field]

    if (rule.required && isEmpty(value)) {
      return { valid: false, field: rule.field, message: rule.message || `请填写${rule.label}` }
    }
    // 非必填且为空则跳过格式校验
    if (isEmpty(value)) continue

    if (typeof rule.validator === 'function' && !rule.validator(value)) {
      return { valid: false, field: rule.field, message: rule.message || `${rule.label}格式不正确` }
    }
  }
  return { valid: true, field: '', message: '' }
}

/**
 * 时间戳/日期串 转 yyyy-MM-dd HH:mm
 */
export function formatDateTime(value) {
  if (isEmpty(value)) return '-'
  const local = String(value).match(/^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2})/)
  if (local) return local[1] + ' ' + local[2]
  const date = new Date(String(value).replace(/-/g, '/'))
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export default {
  patterns,
  isPhone,
  isIdCard,
  isCarNumber,
  maskPhone,
  isEmpty,
  validateModel,
  formatDateTime,
}
