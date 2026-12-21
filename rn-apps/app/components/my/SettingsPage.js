import React, { useState } from 'react';
import {
  Keyboard,
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { stopRealtime } from '../../utils/realtime';
import {
  addServerAddress,
  getServerHistory,
  getServerUrl,
  hasToken,
  removeServerHistory,
  saveServerUrl,
} from '../../utils/storage';
import { DEFAULT_SERVER_URL, normalizeServerUrl } from '../../utils/serverUrl';

export default function SettingsPage({ navigation }) {
  const insets = useSafeAreaInsets();
  const [current] = useState(getServerUrl);
  const [value, setValue] = useState(current);
  const [history, setHistory] = useState(getServerHistory);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [focused, setFocused] = useState(false);
  const selected = normalizeServerUrl(value);
  const changed = selected !== current;
  const canAdd = changed && !history.includes(selected) && !!value.trim();
  const signedIn = hasToken();

  const edit = text => {
    setValue(text);
    setError('');
    setNotice('');
  };

  const add = () => {
    try {
      setHistory(addServerAddress(value));
      Keyboard.dismiss();
      edit(current);
      setNotice('地址已保存，当前连接未改变');
    } catch (e) {
      setError(e.message || '添加地址失败，请重试');
    }
  };

  const forget = url => {
    try {
      setHistory(removeServerHistory(url));
      setNotice('');
      if (selected === url) edit(current);
    } catch {
      setError('删除历史地址失败，请重试');
    }
  };

  const save = () => {
    if (!changed) {
      return;
    }
    try {
      saveServerUrl(value);
    } catch (e) {
      setError(e.message || '地址保存失败，请重试');
      return;
    }
    stopRealtime();
    navigation.reset({ index: 0, routes: [{ name: 'LoginPage' }] });
  };

  return (
    <KeyboardAvoidingView
      style={styles.screen}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <StatusBar barStyle="light-content" backgroundColor="#24292e" />
      <View style={[styles.header, { paddingTop: insets.top }]}>
        <TouchableOpacity
          accessibilityRole="button"
          style={styles.back}
          onPress={() => navigation.goBack()}
        >
          <Text style={styles.backText}>‹ 返回</Text>
        </TouchableOpacity>
        <Text style={styles.title}>设置</Text>
        <View style={styles.back} />
      </View>
      <View style={[styles.body, { paddingBottom: insets.bottom + 12 }]}>
        <View style={styles.panel}>
          <ScrollView
            style={styles.editor}
            contentContainerStyle={styles.card}
            keyboardShouldPersistTaps="handled"
            bounces={false}
          >
            <View style={styles.row}>
              <Text style={styles.label}>接口地址</Text>
              <TouchableOpacity
                accessibilityRole="button"
                onPress={() => edit(DEFAULT_SERVER_URL)}
                style={styles.restore}
              >
                <Text style={styles.link}>恢复默认</Text>
              </TouchableOpacity>
            </View>
            <TextInput
              accessibilityLabel="接口地址"
              style={[
                styles.input,
                focused && styles.focused,
                !!error && styles.invalid,
              ]}
              placeholder={DEFAULT_SERVER_URL}
              placeholderTextColor="#94a3b8"
              value={value}
              onChangeText={edit}
              autoCapitalize="none"
              autoCorrect={false}
              selectTextOnFocus
              keyboardType="url"
              returnKeyType="done"
              clearButtonMode="while-editing"
              onFocus={() => setFocused(true)}
              onBlur={() => setFocused(false)}
            />
            {error ? (
              <Text accessibilityRole="alert" style={styles.error}>
                {error}
              </Text>
            ) : null}
            <Text style={styles.hint}>
              填写服务器地址和端口，无需添加 /api 或 /ws。
            </Text>
            <TouchableOpacity
              accessibilityRole="button"
              accessibilityLabel="添加到地址列表"
              disabled={!canAdd}
              onPress={add}
              style={[styles.add, !canAdd && styles.disabled]}
            >
              <Text style={styles.link}>＋ 添加到地址列表</Text>
            </TouchableOpacity>
            {notice ? <Text style={styles.success}>{notice}</Text> : null}
          </ScrollView>
          <View style={[styles.card, styles.history]}>
            <Text style={styles.label}>选择服务器</Text>
            <ScrollView keyboardShouldPersistTaps="handled" style={styles.addressList}>
              {[current, ...history].map(url => (
                <View key={url} style={styles.historyRow}>
                  <TouchableOpacity
                    accessibilityRole="radio"
                    accessibilityLabel={`选择地址 ${url}`}
                    accessibilityState={{ checked: selected === url }}
                    style={styles.historyChoice}
                    onPress={() => {
                      Keyboard.dismiss();
                      edit(url);
                    }}
                  >
                    <View style={[styles.radio, selected === url && styles.checked]} />
                    <Text style={[styles.historyUrl, selected === url && styles.chosen]}>
                      {url}
                    </Text>
                    {url === current && <Text style={styles.success}>使用中</Text>}
                  </TouchableOpacity>
                  {url !== current && <TouchableOpacity
                    accessibilityRole="button"
                    accessibilityLabel={`删除历史地址 ${url}`}
                    style={styles.forget}
                    onPress={() => forget(url)}
                  >
                    <Text style={styles.forgetText}>删除</Text>
                  </TouchableOpacity>}
                </View>
              ))}
            </ScrollView>
          </View>
          <Text style={styles.notice} numberOfLines={3}>
            {changed && selected ? `将切换至 ${selected}\n` : ''}
            {signedIn ? '切换后需要重新登录，请确认服务器可信。' : '请仅连接可信的服务器。'}
          </Text>
          <TouchableOpacity
            accessibilityRole="button"
            disabled={!changed}
            activeOpacity={0.85}
            style={[styles.save, !changed && styles.disabled]}
            onPress={save}
          >
            <Text style={styles.saveText}>
              {signedIn ? '切换并重新登录' : '切换服务器'}
            </Text>
          </TouchableOpacity>
        </View>
      </View>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: '#f4f6fb' },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: '#24292e',
  },
  back: { width: 80, height: 48, justifyContent: 'center', paddingLeft: 14 },
  backText: { fontSize: 15, color: '#93c5fd', fontWeight: '600' },
  title: { fontSize: 17, color: '#fff', fontWeight: '700' },
  body: { flex: 1, padding: 12, alignItems: 'center' },
  panel: { flex: 1, width: '100%', maxWidth: 540 },
  editor: { flexGrow: 0, flexShrink: 1 },
  addressList: { flex: 1, marginTop: 6 },
  card: {
    padding: 16,
    paddingTop: 6,
    borderRadius: 14,
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#e9ecf3',
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  label: { fontSize: 15, fontWeight: '700', color: '#0f172a' },
  restore: { minHeight: 44, justifyContent: 'center' },
  link: { color: '#405ce0', fontWeight: '600', fontSize: 13 },
  input: {
    height: 48,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#dbe2ee',
    backgroundColor: '#f8fafc',
    paddingHorizontal: 12,
    fontSize: 15,
    color: '#0f172a',
  },
  focused: { borderColor: '#4f6ef7', backgroundColor: '#fff' },
  invalid: { borderColor: '#dc2626' },
  error: { color: '#dc2626', fontSize: 13, marginTop: 8 },
  hint: { color: '#64748b', fontSize: 12, lineHeight: 18, marginTop: 8 },
  add: {
    marginVertical: 10,
    minHeight: 44,
    backgroundColor: '#eef2ff',
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  success: { color: '#047857', fontSize: 13, fontWeight: '600' },
  radio: {
    width: 18, height: 18, borderRadius: 9, marginRight: 10,
    borderWidth: 1, borderColor: '#94a3b8',
  },
  checked: { borderWidth: 5, borderColor: '#405ce0' },
  history: { flex: 1, minHeight: 96, marginTop: 12, paddingTop: 12, paddingBottom: 4 },
  historyRow: {
    flexDirection: 'row',
    alignItems: 'center',
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: '#dbe2ee',
    marginTop: 6,
  },
  historyChoice: {
    flex: 1,
    minHeight: 46,
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 10,
  },
  historyUrl: { flex: 1, fontSize: 14, color: '#334155', marginRight: 8 },
  chosen: { color: '#405ce0', fontWeight: '600' },
  forget: { minHeight: 46, justifyContent: 'center', paddingLeft: 18 },
  forgetText: { color: '#b91c1c', fontSize: 13 },
  notice: {
    fontSize: 13,
    color: '#64748b',
    lineHeight: 20,
    marginVertical: 10,
  },
  save: {
    height: 48,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: '#4f6ef7',
    borderRadius: 12,
  },
  disabled: { opacity: 0.5 },
  saveText: { fontSize: 15, fontWeight: '700', color: '#fff' },
});
