/**
 * 访客申请相关接口（对接 Java 后端）
 */
import { post } from '@/utils/request.js'

/**
 * 提交访客申请单
 * 完整路径：/api/visit-form
 * @param {object} data
 * @param {string} data.openid        访客 openid
 * @param {string} data.phone         访客手机号
 * @param {string} data.idNumber      身份证号
 * @param {string} data.doWhat        来访事务
 * @param {string} data.startTime     开始时间（ISO 8601）
 * @param {string} data.endTime       结束时间（ISO 8601）
 * @param {string} data.fromCompany   来访单位
 * @param {string} data.haveComputer  是否携带电脑
 * @param {string} data.car           车牌号
 * @param {string} data.workLocation  来访地点
 * @param {string} data.visitEmployer 受访人
 * @returns {Promise<*>}
 */
export function submitVisitForm(data) {
  return post('/api/visit-form', data, { loading: true, loadingText: '提交中...' })
}
