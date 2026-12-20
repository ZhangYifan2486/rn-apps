// 原生端默认服务器地址配置。
import { defaultServerUrl } from '../../app.json';

export const DEFAULT_SERVER_URL = defaultServerUrl;

// RN 的 URL 实现对非法主机和端口解析较宽松，这里校验服务器基址。
export function normalizeServerUrl(input) {
  const value = input.trim().replace(/\/+$/, '');
  const parts =
    /^(https?):\/\/([a-z0-9.-]+)(?::(\d{1,5}))?(\/[^\s\\?#]*)?$/i.exec(value);
  if (!parts) {
    return null;
  }
  const [, scheme, host, port, path = ''] = parts;
  if (port && (Number(port) < 1 || Number(port) > 65535)) {
    return null;
  }
  const labels = host.split('.');
  if (/^[\d.]+$/.test(host)) {
    if (
      labels.length !== 4 ||
      labels.some(n => !/^(0|[1-9]\d{0,2})$/.test(n) || Number(n) > 255)
    ) {
      return null;
    }
  } else if (
    host.length > 253 ||
    labels.some(label => !/^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$/i.test(label))
  ) {
    return null;
  }
  return (
    scheme.toLowerCase() +
    '://' +
    host.toLowerCase() +
    (port ? ':' + Number(port) : '') +
    path
  );
}
