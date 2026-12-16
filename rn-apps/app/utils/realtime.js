/**
 * 实时消息 WebSocket 连接（后端 /ws/messages）
 * - 登录后连接，断线自动重连，App 回到前台自动重连；
 * - 未连接时各页面仍有轮询兜底，不影响功能；
 * - 业务页面通过 onRealtimeMessage 订阅服务端推送事件：
 *   - {type:'chat_message', conversationId, message}
 *   - {type:'system_message', message}
 */
import {AppState, Platform} from 'react-native';
import {API_BASE_URL} from './request';
import {getToken} from './storage';

const listeners = new Set();
let socket = null;
let reconnectTimer = null;
let pingTimer = null;
let manualClosed = false;
let retryDelay = 2000;
let appStateSub = null;

const MAX_RETRY_DELAY = 15000;
const PING_INTERVAL = 20000;

const resolveWsBase = () => {
  if (Platform.OS === 'web') {
    if (typeof window === 'undefined' || !window.location) {
      return 'ws://localhost:8080';
    }
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocol}//${window.location.host}`;
  }
  return String(API_BASE_URL || '')
    .replace(/^http/i, 'ws')
    .replace(/\/+$/, '');
};

const dispatch = (payload) => {
  listeners.forEach((listener) => {
    try {
      listener(payload);
    } catch (e) {
      // 单个监听器异常不影响其他监听器
    }
  });
};

const clearTimers = () => {
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  if (pingTimer) {
    clearInterval(pingTimer);
    pingTimer = null;
  }
};

const scheduleReconnect = () => {
  if (manualClosed || reconnectTimer || !getToken()) {
    return;
  }
  const delay = retryDelay;
  retryDelay = Math.min(Math.floor(retryDelay * 1.6), MAX_RETRY_DELAY);
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null;
    connectRealtime();
  }, delay);
};

const closeSocket = () => {
  clearTimers();
  if (!socket) {
    return;
  }
  const old = socket;
  socket = null;
  old.onopen = null;
  old.onmessage = null;
  old.onerror = null;
  old.onclose = null;
  try {
    old.close();
  } catch (e) {
    // 忽略关闭异常
  }
};

const ensureAppStateListener = () => {
  if (appStateSub) {
    return;
  }
  appStateSub = AppState.addEventListener('change', (state) => {
    if (state === 'active' && !manualClosed) {
      retryDelay = 2000;
      connectRealtime();
    }
  });
};

export const connectRealtime = () => {
  manualClosed = false;
  const token = getToken();
  if (!token) {
    return;
  }
  if (socket && (socket.readyState === 0 || socket.readyState === 1)) {
    return;
  }
  closeSocket();
  const url = `${resolveWsBase()}/ws/messages?token=${encodeURIComponent(token)}`;
  let ws;
  try {
    ws = new WebSocket(url);
  } catch (e) {
    scheduleReconnect();
    return;
  }
  socket = ws;
  ws.onopen = () => {
    retryDelay = 2000;
    if (pingTimer) {
      clearInterval(pingTimer);
    }
    pingTimer = setInterval(() => {
      if (ws.readyState === 1) {
        try {
          ws.send('ping');
        } catch (e) {
          // 忽略心跳失败
        }
      }
    }, PING_INTERVAL);
  };
  ws.onmessage = (event) => {
    const raw = event?.data;
    if (!raw || typeof raw !== 'string') {
      return;
    }
    let payload;
    try {
      payload = JSON.parse(raw);
    } catch (e) {
      return;
    }
    if (!payload || payload.type === 'pong') {
      return;
    }
    dispatch(payload);
  };
  ws.onerror = () => {
    // 连接错误后由 onclose 统一触发重连
  };
  ws.onclose = () => {
    if (socket === ws) {
      socket = null;
      clearTimers();
      scheduleReconnect();
    }
  };
};

export const reconnectRealtimeNow = () => {
  if (!getToken()) {
    return;
  }
  retryDelay = 2000;
  closeSocket();
  manualClosed = false;
  connectRealtime();
};

export const stopRealtime = () => {
  manualClosed = true;
  closeSocket();
  if (appStateSub) {
    appStateSub.remove();
    appStateSub = null;
  }
};

export const isRealtimeConnected = () =>
  !!socket && socket.readyState === WebSocket.OPEN;

export const onRealtimeMessage = (listener) => {
  if (typeof listener !== 'function') {
    return () => {};
  }
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
};

/**
 * 启动实时连接（与消息中心同步的生命周期保持一致）
 * 返回清理函数：停止连接、取消 AppState 监听
 */
export const startRealtime = () => {
  ensureAppStateListener();
  connectRealtime();
  return () => stopRealtime();
};
