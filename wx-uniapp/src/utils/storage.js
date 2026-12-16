/**
 * 本地缓存工具：统一加前缀、统一 JSON 序列化
 */
import { STORAGE_PREFIX } from '@/config/index.js'

const buildKey = (key) => `${STORAGE_PREFIX}${key}`

export const storage = {
  /**
   * 写入缓存
   * @param {string} key
   * @param {*} value 任意可序列化数据
   */
  set(key, value) {
    try {
      uni.setStorageSync(buildKey(key), JSON.stringify(value))
      return true
    } catch (e) {
      console.error('[storage.set]', e)
      return false
    }
  },

  /**
   * 读取缓存
   * @param {string} key
   * @param {*} defaultValue 不存在时的默认值
   */
  get(key, defaultValue = '') {
    try {
      const raw = uni.getStorageSync(buildKey(key))
      if (raw === '' || raw === null || raw === undefined) return defaultValue
      return typeof raw === 'string' ? JSON.parse(raw) : raw
    } catch (e) {
      return defaultValue
    }
  },

  /**
   * 删除指定缓存
   */
  remove(key) {
    try {
      uni.removeStorageSync(buildKey(key))
      return true
    } catch (e) {
      return false
    }
  },

  /**
   * 清空当前项目的缓存（只清理带前缀的 key）
   */
  clear() {
    try {
      const { keys = [] } = uni.getStorageInfoSync()
      keys.filter((k) => k.startsWith(STORAGE_PREFIX)).forEach((k) => uni.removeStorageSync(k))
      return true
    } catch (e) {
      return false
    }
  },
}

export default storage
