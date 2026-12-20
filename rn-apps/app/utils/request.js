import axios from 'axios';
import { Alert } from 'react-native';
import {getServerUrl, getToken} from './storage';

// 原生端统一通过已配置的服务器基址访问接口。
export const getApiBaseUrl = () => getServerUrl();

const request = axios.create({
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// 请求拦截器 — 自动携带 token
request.interceptors.request.use(
  (config) => {
    config.baseURL = getApiBaseUrl();
    const token = getToken();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    console.log(`[Request] ${config.method?.toUpperCase()} ${config.url}`);
    return config;
  },
  (error) => Promise.reject(error),
);

// 响应拦截器 — 统一错误处理
request.interceptors.response.use(
  (response) => {
    if (response.config.baseURL !== getApiBaseUrl()) {
      return Promise.reject(new Error('服务器已切换'));
    }
    const { data } = response;
    // 如果后端返回了自定义 code 非 0，也视为错误
    if (data.code !== undefined && data.code !== 0 && data.code !== 200) {
      Alert.alert('请求失败', data.message || '未知错误');
      return Promise.reject(new Error(data.message || '请求失败'));
    }
    return data;
  },
  (error) => {
    if (error.config && error.config.baseURL !== getApiBaseUrl()) {
      return Promise.reject(new Error('服务器已切换'));
    }
    let message = '请求失败，请稍后重试';
    if (error.code === 'ECONNABORTED') {
      message = '请求超时，请检查网络后重试';
    } else if (error.response) {
      const status = error.response.status;
      const messages = {
        400: '请求参数错误',
        401: '未登录，请重新登录',
        403: '无权限访问',
        404: '请求的资源不存在',
        429: '操作过于频繁，请稍后再试',
        500: '服务器内部错误',
      };
      message = error.response.data?.message || messages[status] || `服务器错误 (${status})`;
    } else {
      message = '无法连接到服务器，请检查网络';
    }
    // 登录失败由登录页内联展示提示，避免重复弹窗
    const isLoginRequest = String(error.config?.url || '').includes('/api/staff/login');
    if (!isLoginRequest) {
      Alert.alert('请求失败', message);
    }
    const wrappedError = new Error(message);
    wrappedError.response = error.response;
    return Promise.reject(wrappedError);
  },
);

export default request;
