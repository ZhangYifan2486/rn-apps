/**
 * 统一请求封装
 * 页面禁止直接调用 uni.request，统一走本文件的 get / post / put / del
 */
import {
  API_BASE_URL,
  REQUEST_TIMEOUT,
  SUCCESS_CODE,
  UNAUTHORIZED_CODE,
  FORBIDDEN_CODE,
  TOKEN_KEY,
  PROFILE_KEY,
} from '@/config/index.js'
import { storage } from '@/utils/storage.js'

// 对外暴露的接口基础地址（axios 风格实例的 baseURL）
export const baseURL = API_BASE_URL

// 并发 loading 计数，避免多个请求互相把 loading 关掉
let loadingCount = 0

function showLoading(title) {
  if (loadingCount === 0) {
    uni.showLoading({ title: title || '加载中...', mask: true })
  }
  loadingCount += 1
}

function hideLoading() {
  loadingCount = Math.max(loadingCount - 1, 0)
  if (loadingCount === 0) {
    uni.hideLoading()
  }
}

function toast(title) {
  uni.showToast({ title: title || '请求失败', icon: 'none', duration: 2000 })
}

/**
 * 拼接完整请求地址
 * baseURL 本身已带 /api 前缀（如 http://localhost:8080/api），
 * 因此接口路径写 /visitor/wx-login 或 /api/visitor/wx-login 结果一致，不会拼出 /api/api
 */
function toFullUrl(url) {
  if (/^https?:\/\//i.test(url)) return url
  const base = API_BASE_URL.replace(/\/+$/, '')
  let path = url.charAt(0) === '/' ? url : `/${url}`
  if (base.endsWith('/api') && (path === '/api' || path.startsWith('/api/'))) {
    path = path.slice(4)
  }
  return `${base}${path}`
}

export function clearSession() {
  for (const key of [TOKEN_KEY, PROFILE_KEY, 'phone', 'openid']) storage.remove(key)
  uni.$emit('visitor-logout')
}

function handleUnauthorized(header) {
  if (header.Authorization !== 'Bearer ' + storage.get(TOKEN_KEY, '')) return
  clearSession()
  toast('登录状态已失效，请重新登录')
}

function buildHeader(header, auth) {
  const baseHeader = {
    'Content-Type': 'application/json;charset=UTF-8',
  }
  const token = auth ? storage.get(TOKEN_KEY, '') : ''
  if (token) {
    baseHeader.Authorization = `Bearer ${token}`
  }
  return Object.assign(baseHeader, header)
}

/**
 * 核心请求方法
 * @param {object} options
 * @param {string} options.url     接口路径，支持以 http 开头的完整地址
 * @param {string} [options.method=GET]
 * @param {object} [options.data]  请求参数
 * @param {object} [options.header]自定义请求头
 * @param {boolean}[options.loading=false]  是否展示全局 loading
 * @param {string} [options.loadingText]
 * @param {boolean}[options.auth=true]      是否携带 token
 * @param {boolean}[options.showError=true] 是否自动 toast 错误提示
 */
export function request(options) {
  const config = options || {}
  const {
    url,
    method = 'GET',
    data = {},
    header = {},
    timeout = REQUEST_TIMEOUT,
    loading = false,
    loadingText = '加载中...',
    auth = true,
    showError = true,
  } = config

  if (!url) {
    return Promise.reject(new Error('请求地址不能为空'))
  }

  if (loading) showLoading(loadingText)

  return new Promise((resolve, reject) => {
    const headers = buildHeader(header, auth)
    uni.request({
      url: toFullUrl(url),
      method: String(method).toUpperCase(),
      data,
      timeout,
      header: headers,
      success: (res) => {
        const statusCode = res.statusCode
        const body = res.data

        // HTTP 层错误
        if (statusCode === UNAUTHORIZED_CODE) {
          handleUnauthorized(headers)
          reject({ code: UNAUTHORIZED_CODE, msg: '登录状态已失效' })
          return
        }
        if (statusCode === FORBIDDEN_CODE) {
          if (showError) toast('无操作权限')
          reject({ code: FORBIDDEN_CODE, msg: '无操作权限' })
          return
        }
        if (statusCode < 200 || statusCode >= 300) {
          const msg = `网络异常（${statusCode}）`
          if (showError) toast(msg)
          reject(new Error(msg))
          return
        }

        // 业务层：统一返回体 { code, msg, data }
        if (body && typeof body === 'object' && 'code' in body) {
          if (body.code === SUCCESS_CODE || body.code === 0) {
            resolve(body.data === undefined ? body : body.data)
          } else if (body.code === UNAUTHORIZED_CODE) {
            handleUnauthorized(headers)
            reject(body)
          } else {
            if (showError) toast(body.msg || body.message || '操作失败')
            reject(body)
          }
          return
        }

        // 非标准返回体，原样返回
        resolve(body)
      },
      fail: (err) => {
        const errMsg = (err && err.errMsg) || ''
        const msg = errMsg.indexOf('timeout') > -1 ? '请求超时，请重试' : '网络连接失败，请检查网络'
        if (showError) toast(msg)
        reject(err)
      },
      complete: () => {
        if (loading) hideLoading()
      },
    })
  })
}

export const get = (url, params, options) =>
  request(Object.assign({ url, method: 'GET', data: params }, options))

export const post = (url, data, options) =>
  request(Object.assign({ url, method: 'POST', data }, options))

export const put = (url, data, options) =>
  request(Object.assign({ url, method: 'PUT', data }, options))

export const del = (url, params, options) =>
  request(Object.assign({ url, method: 'DELETE', data: params }, options))

/**
 * axios 风格请求实例
 * 小程序运行时没有 XMLHttpRequest，axios 原生包无法直接使用，
 * 因此基于 uni.request 提供与 axios 一致的调用习惯。
 * 完整地址 = http.baseURL + 接口路径
 *   http.get('/visit-form/my')
 */
export const http = {
  baseURL,
  request,
  get: (url, params, options) => get(url, params, options),
  post: (url, data, options) => post(url, data, options),
  put: (url, data, options) => put(url, data, options),
  delete: (url, params, options) => del(url, params, options),
}

export default request
