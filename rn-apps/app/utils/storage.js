/**
 * 本地存储封装（基于 MMKV）
 */
import {MMKV} from 'react-native-mmkv';
import {DEFAULT_SERVER_URL, normalizeServerUrl} from './serverUrl';

export const storage = new MMKV();

const SERVER_URL_KEY = 'server_url';
const SERVER_HISTORY_KEY = 'server_url_history';
const SERVER_HISTORY_LIMIT = 10;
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

// 当前地址单独保存。历史列表只展示可以切换回去的地址。
export const getServerHistory = () => {
    try {
        const saved = JSON.parse(storage.getString(SERVER_HISTORY_KEY) || '[]');
        if (!Array.isArray(saved)) return [];
        const current = getServerUrl();
        const urls = new Set();
        for (const item of saved) {
            const url = typeof item === 'string' && normalizeServerUrl(item);
            if (url && url !== current) urls.add(url);
            if (urls.size === SERVER_HISTORY_LIMIT) break;
        }
        return [...urls];
    } catch {
        return [];
    }
};

// 只保存候选地址，不切换请求目标，也不改动登录状态。
export const addServerAddress = input => {
    const url = normalizeServerUrl(input);
    if (!url) throw new Error('请输入有效的 HTTP 或 HTTPS 服务器地址');
    const history = getServerHistory();
    if (url === getServerUrl() || history.includes(url)) return history;
    if (history.length >= SERVER_HISTORY_LIMIT) {
        throw new Error('已保存 10 个备用地址，请先删除不再使用的地址');
    }
    const next = [url, ...history];
    storage.set(SERVER_HISTORY_KEY, JSON.stringify(next));
    return next;
};

export const removeServerHistory = url => {
    const remaining = getServerHistory().filter(item => item !== url);
    storage.set(SERVER_HISTORY_KEY, JSON.stringify(remaining));
    return remaining;
};

export const saveServerUrl = input => {
    const url = normalizeServerUrl(input);
    if (!url) {
        throw new Error('请输入有效的 HTTP 或 HTTPS 服务器地址');
    }
    const previous = getServerUrl();
    if (url === previous) {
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
    // 首次升级也能保留之前生效的地址，历史写入失败不能中断切换后的重新登录。
    try {
        const history = [previous, ...getServerHistory().filter(item => item !== previous)];
        storage.set(SERVER_HISTORY_KEY, JSON.stringify(history.slice(0, SERVER_HISTORY_LIMIT)));
    } catch {
        console.warn('接口地址已切换，但历史记录未能保存');
    }
    return true;
};

export default {
    getServerUrl,
    getServerHistory,
    addServerAddress,
    removeServerHistory,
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
