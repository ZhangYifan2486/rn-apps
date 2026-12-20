/**
 * 消息中心：进入 App / 回到前台时增量拉取站内消息并弹本地通知。
 * 游标按服务器和职员保存在 MMKV，默认地址沿用旧游标。
 */
import {AppState, PermissionsAndroid, Platform} from 'react-native';
import {messageApi, staffApi} from '../api';
import {DEFAULT_SERVER_URL} from './serverUrl';
import {
    getServerUrl,
    getStaffUsername,
    getToken,
    setStaffUsername,
    storage,
} from './storage';
import {sendLocalNotification} from './NotificationHelper';
import {connectRealtime, onRealtimeMessage, stopRealtime} from './realtime';

const CURSOR_PREFIX = 'last_receiver_id_';
const PAGE_SIZE = 100;

let syncing = false;
let appStateSubscription = null;

const cursorKey = (username) => {
    const url = getServerUrl();
    return url === DEFAULT_SERVER_URL
        ? `${CURSOR_PREFIX}${username}`
        : `${CURSOR_PREFIX}${encodeURIComponent(url)}:${username}`;
};

const readCursor = (username) => {
    const value = storage.getNumber(cursorKey(username));
    return Number.isFinite(value) && value > 0 ? value : 0;
};

const writeCursor = (username, value) => {
    if (value > 0) {
        storage.set(cursorKey(username), value);
    }
};

const resolveUsername = async () => {
    let username = getStaffUsername();
    if (username) {
        return username;
    }
    try {
        const me = await staffApi.me();
        username = me?.username || '';
        if (username) {
            setStaffUsername(username);
        }
    } catch (e) {
        // 获取用户信息失败时使用兜底 key，不阻断消息拉取
    }
    return username || 'staff';
};

const ensureNotificationPermission = async () => {
    if (Platform.OS !== 'android' || Platform.Version < 33) {
        return;
    }
    try {
        await PermissionsAndroid.request(
            PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS,
        );
    } catch (e) {
        // 忽略权限申请异常
    }
};

export const syncMessages = async ({notify = true} = {}) => {
    const token = getToken();
    if (syncing || !token) {
        return [];
    }
    syncing = true;
    try {
        const username = await resolveUsername();
        let afterId = readCursor(username);
        const pulled = [];
        let hasMore = true;
        while (hasMore) {
            if (getToken() !== token) {
                return [];
            }
            const rows = await messageApi.pull({afterId, size: PAGE_SIZE});
            if (getToken() !== token) {
                return [];
            }
            const list = Array.isArray(rows) ? rows : [];
            pulled.push(...list);
            if (list.length) {
                const last = list[list.length - 1];
                if (last?.receiverId != null) {
                    afterId = Math.max(afterId, Number(last.receiverId) || 0);
                    writeCursor(username, afterId);
                }
            }
            hasMore = list.length === PAGE_SIZE;
        }
        if (notify && pulled.length) {
            await ensureNotificationPermission();
            pulled.forEach((msg) => {
                sendLocalNotification(msg.title || '系统消息', msg.content || '', {
                    subText: msg.type === 'SYSTEM' ? '系统消息' : msg.type || '',
                });
            });
        }
        return pulled;
    } catch (e) {
        console.log('[MessageCenter] 拉取消息失败', e?.message || e);
        return [];
    } finally {
        syncing = false;
    }
};

/**
 * 启动消息同步：立即拉取一次，建立 WebSocket 实时连接；
 * 收到 system_message 推送时立即增量同步并弹通知；
 * 另保留 15 秒轮询与回前台同步作为兜底。
 * 返回清理函数，用于页面卸载时取消监听并断开实时连接。
 */
export const startMessageSync = () => {
    if (appStateSubscription) {
        return () => {};
    }
    syncMessages();
    connectRealtime();
    const offRealtime = onRealtimeMessage((event) => {
        if (event?.type === 'system_message') {
            syncMessages({notify: true});
        }
    });
    appStateSubscription = AppState.addEventListener('change', (state) => {
        if (state === 'active') {
            syncMessages();
            connectRealtime();
        }
    });
    const timer = setInterval(() => {
        if (AppState.currentState === 'active') {
            syncMessages();
        }
    }, 15000);
    return () => {
        clearInterval(timer);
        offRealtime();
        stopRealtime();
        if (appStateSubscription) {
            appStateSubscription.remove();
            appStateSubscription = null;
        }
    };
};
