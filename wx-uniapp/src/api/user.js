/**
 * 访客账号相关接口
 */
import { get, post } from '@/utils/request.js'

/**
 * 微信手机号授权登录（同时完成访客建档）
 * 完整路径：/api/visitor/wx-login-code
 * @param {object} data
 * @param {string} data.code       uni.login 获取的临时登录凭证
 * @param {string} data.phoneCode  button open-type="getPhoneNumber" 回调中的 code
 * @param {string} data.name       用户昵称（由 input type="nickname" 采集）
 * @returns {Promise<{token:string, phone:string}>}
 */
export function wxPhoneLogin(data) {
  return post('/visitor/wx-login-code', data, { loading: true, loadingText: '登录中...', auth: false })
}