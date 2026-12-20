/**
 * 本地存储封装（基于 MMKV）
 */
import {MMKV} from 'react-native-mmkv';
import {DEFAULT_SERVER_URL, normalizeServerUrl} from './serverUrl';

export const storage = new MMKV();

const SERVER_URL_KEY = 'server_url';
const TOKEN_KEY = 'token';
const STAFF_USERNAME_KEY = 'staff_username';

// 读取 token
export const getToken = () => storage.getString(TOKEN_KEY) || null;

// 保存 token
export const setToken = (token) => {
    if (token) {
        storage.set(TOKEN_KEY, token);
    }
};

// 清除 token
export const removeToken = () => storage.delete(TOKEN_KEY);

// 是否存在 token
export const hasToken = () => !!getToken();

// 当前登录职员用户名（用于按人保存消息拉取游标）
export const getStaffUsername = () => storage.getString(STAFF_USERNAME_KEY) || '';

export const setStaffUsername = (username) => {
    if (username) {
        storage.set(STAFF_USERNAME_KEY, String(username));
    }
};

export const removeStaffUsername = () => storage.delete(STAFF_USERNAME_KEY);

export const getServerUrl = () => storage.getString(SERVER_URL_KEY) || DEFAULT_SERVER_URL;

export const saveServerUrl = input => {
    const url = normalizeServerUrl(input);
    if (!url) {
        throw new Error('请输入有效的 HTTP 或 HTTPS 服务器地址');
    }
    if (url === getServerUrl()) {
        return false;
    }
    // 先清理旧服务的身份，再切换地址，防止凭证随请求发送到新服务。
    removeToken();
    removeStaffUsername();
    if (getToken()) {
        throw new Error('无法清除旧登录信息，请重试');
    }
    if (url === DEFAULT_SERVER_URL) {
        storage.delete(SERVER_URL_KEY);
    } else {
        storage.set(SERVER_URL_KEY, url);
    }
    if (getServerUrl() !== url) {
        throw new Error('保存失败，请检查本机存储是否可用');
    }
    return true;
};

export default {
    getServerUrl,
    saveServerUrl,
    storage,
    getToken,
    setToken,
    removeToken,
    hasToken,
    getStaffUsername,
    setStaffUsername,
    removeStaffUsername,
};
