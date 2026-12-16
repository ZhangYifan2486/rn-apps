/**
 * 本地存储封装（基于 MMKV）
 */
import {MMKV} from 'react-native-mmkv';

export const storage = new MMKV();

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

export default {
    storage,
    getToken,
    setToken,
    removeToken,
    hasToken,
    getStaffUsername,
    setStaffUsername,
    removeStaffUsername,
};
