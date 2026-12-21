import React from 'react';
import ThemeProvider, { palettes } from '../app/utils/ThemeContext';
import { ScrollView, StyleSheet, Text, TextInput, TouchableOpacity } from 'react-native';
import { act, create } from 'react-test-renderer';
import SettingsPage from '../app/components/my/SettingsPage';
import MyPage from '../app/components/my/MyPage';
import { staffApi } from '../app/api';
import request from '../app/utils/request';
import { connectRealtime, stopRealtime } from '../app/utils/realtime';
import { DEFAULT_SERVER_URL, normalizeServerUrl } from '../app/utils/serverUrl';
import {
  getServerHistory,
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
  expect(getServerHistory()).toEqual([]);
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
      .find(button => button.findAllByType(Text).some(t => t.props.children === label))
      .props.onPress();
  expect(input().value).toBe('http://localhost:9999');
  await act(async () => press('恢复默认'));
  expect(input().value).toBe(DEFAULT_SERVER_URL);
  expect(getServerUrl()).toBe('http://localhost:9999');
  await act(async () => press('切换并重新登录'));
  expect(getServerUrl()).toBe(DEFAULT_SERVER_URL);
  expect(getToken()).toBeNull();
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 0,
    routes: [{ name: 'LoginPage' }],
  });
  await act(async () => tree.unmount());
});

test('升级后保留原有地址，重复切换按最近使用排序，最多显示十条', () => {
  const a = 'https://a.example.org';
  const b = 'https://b.example.org';
  storage.set('server_url', a);
  saveServerUrl(b);
  expect(getServerHistory()).toEqual([a]);
  saveServerUrl('https://A.example.org/');
  expect(getServerHistory()).toEqual([b]);
  saveServerUrl(DEFAULT_SERVER_URL);
  expect(getServerHistory()).toEqual([a, b]);
  for (let i = 0; i < 12; i++) saveServerUrl(`http://localhost:${8000 + i}`);
  expect(getServerHistory()).toEqual(
    Array.from({ length: 10 }, (_, i) => `http://localhost:${8010 - i}`),
  );
});

test('历史记录异常时仍能切换，历史地址不能含凭证', () => {
  storage.set('server_url_history', '{');
  expect(getServerHistory()).toEqual([]);
  storage.set('server_url_history', JSON.stringify([false, 'https://user:pass@example.org']));
  saveServerUrl('http://localhost:8081');
  expect(getServerHistory()).toEqual([DEFAULT_SERVER_URL]);
});

test('可以提前添加多个地址，重开后点选，确认切换前保留原登录', async () => {
  const navigation = { reset: jest.fn() };
  const a = 'https://one.example.org';
  const b = 'http://localhost:8090';
  setToken('active');
  let tree;
  const open = () => act(async () => {
    tree = create(<SettingsPage navigation={navigation} />);
  });
  const press = label => act(async () => {
    tree.root.findByProps({ accessibilityLabel: label }).props.onPress();
  });
  await open();
  for (const url of [a, b]) {
    await act(async () => tree.root.findByType(TextInput).props.onChangeText(url + '/'));
    await press('添加到地址列表');
  }
  expect(getServerHistory()).toEqual([b, a]);
  const addressList = tree.root.findAllByType(ScrollView)
    .find(view => view.findAllByProps({ accessibilityLabel: `选择地址 ${b}` }).length);
  expect(addressList.findAllByType(TextInput)).toHaveLength(0);
  expect(addressList.findAllByType(Text).some(t => t.props.children === '切换并重新登录')).toBe(false);
  expect(navigation.reset).not.toHaveBeenCalled();
  await act(async () => tree.unmount());
  await open();
  await press(`选择地址 ${a}`);
  expect(tree.root.findByProps({ accessibilityLabel: `选择地址 ${a}` }).props.accessibilityState.checked).toBe(true);
  expect(getServerUrl()).toBe(DEFAULT_SERVER_URL);
  expect(getToken()).toBe('active');
  await act(async () => tree.unmount());
});

test('历史地址点选只回填，确认才切换，重新进入设置可删除旧地址', async () => {
  const a = 'https://one.example.org';
  const b = 'https://two.example.org';
  saveServerUrl(a);
  saveServerUrl(b);
  setToken('active');
  const navigation = { reset: jest.fn() };
  let tree;
  const open = () => act(async () => {
    tree = create(<SettingsPage navigation={navigation} />);
  });
  const press = label => act(async () => {
    tree.root.findByProps({ accessibilityLabel: label }).props.onPress();
  });
  await open();
  await press(`选择地址 ${a}`);
  expect(tree.root.findByType(TextInput).props.value).toBe(a);
  expect(getServerUrl()).toBe(b);
  expect(getToken()).toBe('active');
  await act(async () => {
    tree.root.findAllByType(TouchableOpacity)
      .find(button => button.findAllByType(Text).some(t => t.props.children === '切换并重新登录'))
      .props.onPress();
  });
  expect(getServerUrl()).toBe(a);
  expect(getToken()).toBeNull();
  expect(getServerHistory()[0]).toBe(b);
  await act(async () => tree.unmount());
  await open();
  expect(tree.root.findByType(TextInput).props.value).toBe(a);
  await press(`删除历史地址 ${b}`);
  expect(getServerHistory()).not.toContain(b);
  expect(getServerUrl()).toBe(a);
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
      accessibilityLabel: '设置，主题与接口地址',
    });
    await act(async () => settings.props.onPress());
    expect(navigation.navigate).toHaveBeenCalledWith('SettingsPage');
  } finally {
    me.mockRestore();
    await act(async () => tree.unmount());
  }
});

test('主题切换即时生效并独立保存，不重置表单或登录信息', async () => {
  const navigation = {reset: jest.fn()};
  storage.set('app_theme', 'unknown');
  setToken('active');
  let tree;
  const open = () => act(async () => {
    tree = create(<ThemeProvider><SettingsPage navigation={navigation} /></ThemeProvider>);
  });
  const choice = label => tree.root.findByProps({accessibilityLabel: label + '主题'});
  const input = () => tree.root.findByType(TextInput);
  await open();
  expect(choice('蓝色').props.accessibilityState.checked).toBe(true);
  const draft = 'https://test.example.org';
  await act(async () => input().props.onChangeText(draft));
  for (const [label, key] of [['黄色', 'yellow'], ['绿色', 'green'], ['黑色', 'black']]) {
    await act(async () => choice(label).props.onPress());
    expect(choice(label).props.accessibilityState.checked).toBe(true);
    expect(StyleSheet.flatten(input().props.style).backgroundColor).toBe(palettes[key].field);
    expect(input().props.value).toBe(draft);
  }
  expect(getToken()).toBe('active');
  expect(getServerUrl()).toBe(DEFAULT_SERVER_URL);
  expect(navigation.reset).not.toHaveBeenCalled();
  await act(async () => tree.unmount());
  await open();
  expect(choice('黑色').props.accessibilityState.checked).toBe(true);
  await act(async () => choice('蓝色').props.onPress());
  expect(choice('蓝色').props.accessibilityState.checked).toBe(true);
  await act(async () => tree.unmount());
});
