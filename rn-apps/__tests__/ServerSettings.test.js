import React from 'react';
import { Text, TextInput, TouchableOpacity } from 'react-native';
import { act, create } from 'react-test-renderer';
import SettingsPage from '../app/components/my/SettingsPage';
import MyPage from '../app/components/my/MyPage';
import { staffApi } from '../app/api';
import request from '../app/utils/request';
import { connectRealtime, stopRealtime } from '../app/utils/realtime';
import { DEFAULT_SERVER_URL, normalizeServerUrl } from '../app/utils/serverUrl';
import {
  getServerUrl,
  getStaffUsername,
  getToken,
  saveServerUrl,
  setStaffUsername,
  setToken,
  storage,
} from '../app/utils/storage';

jest.mock('react-native-safe-area-context', () => ({
  useSafeAreaInsets: () => ({ top: 20, bottom: 10 }),
}));
jest.mock('react-native-mmkv', () => ({ MMKV: Map }));

beforeEach(() => {
  storage.clear();
  storage.getString = storage.get.bind(storage);
});

test.each([
  '',
  'ftp://example.org',
  'http://',
  'http://192.168.0.300',
  'http://example.org:0',
  'http://example.org:65536',
  'https://user:pass@example.org',
  'http://server name',
  'http://example.org?key=1',
  'https://example.org/#abc',
])('拒绝无效地址 %s，保留原会话', value => {
  setToken('original');
  expect(() => saveServerUrl(value)).toThrow();
  expect(getServerUrl()).toBe('http://192.168.5.47:8080');
  expect(getToken()).toBe('original');
});

test('地址规范化，未更换服务器时保留登录信息', () => {
  expect(normalizeServerUrl(' HTTPS://Example.ORG:8443/Dept/ ')).toBe(
    'https://example.org:8443/Dept',
  );
  setToken('old');
  expect(saveServerUrl(DEFAULT_SERVER_URL + '/')).toBe(false);
  expect(getToken()).toBe('old');
});

test('切换后 HTTP 和 WebSocket 使用新地址，旧令牌不会转发', async () => {
  const adapter = jest.fn(async config => ({ config, data: { code: 200 } }));
  const originalSocket = global.WebSocket;
  global.WebSocket = jest.fn(() => ({ close: jest.fn() }));
  try {
    setToken('old');
    setStaffUsername('worker');
    await request.get('/api/staff/me', { adapter });
    expect(adapter.mock.calls[0][0].baseURL).toBe(DEFAULT_SERVER_URL);
    saveServerUrl('https://new.example.org:8443/gateway/');
    expect(getStaffUsername()).toBe('');
    expect(getToken()).toBeNull();
    await request.post('/api/staff/login', {}, { adapter });
    expect(adapter.mock.calls[1][0].baseURL).toBe(
      'https://new.example.org:8443/gateway',
    );
    expect(adapter.mock.calls[1][0].headers.Authorization).toBeUndefined();
    setToken('new');
    connectRealtime();
    expect(global.WebSocket).toHaveBeenCalledWith(
      'wss://new.example.org:8443/gateway/ws/messages?token=new',
    );
  } finally {
    stopRealtime();
    global.WebSocket = originalSocket;
  }
});

test('设置页恢复默认后点击保存，清除旧连接并返回登录页', async () => {
  saveServerUrl('http://localhost:9999');
  setToken('active');
  const navigation = { goBack: jest.fn(), reset: jest.fn() };
  let tree;
  await act(async () => {
    tree = create(<SettingsPage navigation={navigation} />);
  });
  const input = () => tree.root.findByType(TextInput).props;
  const press = label =>
    tree.root
      .findAllByType(TouchableOpacity)
      .find(button => button.findByType(Text).props.children === label)
      .props.onPress();
  expect(input().value).toBe('http://localhost:9999');
  await act(async () => press('恢复默认'));
  expect(input().value).toBe(DEFAULT_SERVER_URL);
  expect(getServerUrl()).toBe('http://localhost:9999');
  await act(async () => press('保存并重新登录'));
  expect(getServerUrl()).toBe(DEFAULT_SERVER_URL);
  expect(getToken()).toBeNull();
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 0,
    routes: [{ name: 'LoginPage' }],
  });
  await act(async () => tree.unmount());
});

test('我的页面可直接打开独立设置页，即使当前接口无法连接', async () => {
  const me = jest
    .spyOn(staffApi, 'me')
    .mockRejectedValue(new Error('连接失败'));
  const navigation = { navigate: jest.fn() };
  let tree;
  try {
    await act(async () => {
      tree = create(<MyPage navigation={navigation} />);
    });
    const settings = tree.root.findByProps({
      accessibilityLabel: '设置，接口地址',
    });
    await act(async () => settings.props.onPress());
    expect(navigation.navigate).toHaveBeenCalledWith('SettingsPage');
  } finally {
    me.mockRestore();
    await act(async () => tree.unmount());
  }
});
