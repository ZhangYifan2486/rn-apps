import React, { useState } from 'react';
import {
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
import { getServerUrl, hasToken, saveServerUrl } from '../../utils/storage';
import { DEFAULT_SERVER_URL, normalizeServerUrl } from '../../utils/serverUrl';

export default function SettingsPage({ navigation }) {
  const insets = useSafeAreaInsets();
  const [current] = useState(getServerUrl);
  const [value, setValue] = useState(current);
  const [error, setError] = useState('');
  const [focused, setFocused] = useState(false);
  const changed = normalizeServerUrl(value) !== current;
  const signedIn = hasToken();

  const edit = text => {
    setValue(text);
    setError('');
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
      <ScrollView
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={[
          styles.body,
          { paddingBottom: insets.bottom + 24 },
        ]}
      >
        <View style={styles.panel}>
          <View style={styles.card}>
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
            <View style={styles.currentRow}>
              <Text style={styles.caption}>当前使用</Text>
              <Text selectable style={styles.address}>
                {current}
              </Text>
            </View>
          </View>
          <Text style={styles.notice}>
            {signedIn
              ? '切换后需要重新登录。请确认服务器地址可信，再输入账号和密码。'
              : '设置仅保存在本机。请仅连接可信的服务器。'}
          </Text>
          <TouchableOpacity
            accessibilityRole="button"
            disabled={!changed}
            activeOpacity={0.85}
            style={[styles.save, !changed && styles.disabled]}
            onPress={save}
          >
            <Text style={styles.saveText}>
              {signedIn ? '保存并重新登录' : '保存地址'}
            </Text>
          </TouchableOpacity>
        </View>
      </ScrollView>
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
  body: { padding: 16, alignItems: 'center' },
  panel: { width: '100%', maxWidth: 540 },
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
  currentRow: {
    flexDirection: 'row',
    alignItems: 'center',
    borderTopWidth: 1,
    borderTopColor: '#edf1f7',
    marginTop: 16,
    paddingTop: 14,
  },
  caption: { fontSize: 12, color: '#64748b', marginRight: 12 },
  address: { fontSize: 13, flex: 1, textAlign: 'right', color: '#334155' },
  notice: {
    fontSize: 13,
    color: '#64748b',
    lineHeight: 20,
    marginVertical: 16,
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
