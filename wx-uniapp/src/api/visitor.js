import { get, post } from '@/utils/request.js'
import { PAGE_SIZE } from '@/config/index.js'

export const submitVisitForm = data =>
  post('/visit-form', data, { loading: true, loadingText: '提交中...' })

export const findContacts = name => get('/visit-form/contacts', { name })

const statuses = ['待审批', '已通过', '已拒绝']

export async function myApplications(current, status) {
  return get('/visit-form/my', { current, size: PAGE_SIZE, status: statuses[status] || '' })
}

export const myApplication = id => get('/visit-form/my/' + encodeURIComponent(id))

export function toApplication(data) {
  return {
    ...data, status: statuses.indexOf(data.status), company: data.fromCompany,
    matter: data.doWhat, carNumber: data.car, hasComputer: data.haveComputer,
    idCard: data.idNumber
  }
}
