import { get, post, del } from '@/utils/request.js'

export const loginByCode = code => post('/visitor/wx-login-code', { code }, { auth: false })
export const getProfile = () => get('/visitor/me')
export const logout = () => post('/visitor/logout')
export const deleteCar = () => del('/visitor/car')
