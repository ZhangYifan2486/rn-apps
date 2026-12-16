// Lightweight Web stubs for native-only React Native modules

export class MMKV {
  constructor(config = {}) {
    this.prefix = config.id ? `${config.id}:` : 'mmkv:';
  }
  set(key, value) {
    try {
      localStorage.setItem(this.prefix + key, String(value));
    } catch {}
  }
  getString(key) {
    try {
      return localStorage.getItem(this.prefix + key) ?? undefined;
    } catch {
      return undefined;
    }
  }
  getNumber(key) {
    const v = this.getString(key);
    return v !== undefined ? Number(v) : undefined;
  }
  getBoolean(key) {
    const v = this.getString(key);
    return v !== undefined ? v === 'true' : undefined;
  }
  contains(key) {
    return this.getString(key) !== undefined;
  }
  delete(key) {
    try {
      localStorage.removeItem(this.prefix + key);
    } catch {}
  }
  clearAll() {
    try {
      localStorage.clear();
    } catch {}
  }
}

export const PERMISSIONS = { ANDROID: {}, IOS: {} };
export const RESULTS = {
  UNAVAILABLE: 'unavailable',
  DENIED: 'denied',
  BLOCKED: 'blocked',
  GRANTED: 'granted',
  LIMITED: 'limited',
};
export async function check() {
  return RESULTS.GRANTED;
}
export async function request() {
  return RESULTS.GRANTED;
}

export const CameraRoll = {
  save: async () => '',
  getPhotos: async () => ({ edges: [], page_info: { has_next_page: false } }),
};

export const RNFetchBlob = {
  fs: { dirs: { DocumentDir: '', CacheDir: '', DownloadDir: '' } },
  config: () => ({ fetch: async () => ({ path: () => '', data: '' }) }),
};

export const PushNotification = {
  configure: () => {},
  localNotification: () => {},
  cancelAllLocalNotifications: () => {},
};

export const I18n = {
  t: (key) => key,
  locale: 'zh-CN',
};

function nativeStubDefault() {
  return ({ children }) => children ?? null;
}

Object.assign(nativeStubDefault, {
  MMKV,
  PERMISSIONS,
  RESULTS,
  check,
  request,
  CameraRoll,
  ...RNFetchBlob,
  ...PushNotification,
  ...I18n,
});

export default nativeStubDefault;
