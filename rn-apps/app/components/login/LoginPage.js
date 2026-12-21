/**
 * 登录页
 * 登录成功后保存 token 并进入主 tab 页
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useEffect, useState} from 'react';
import {
    ActivityIndicator,
    Alert,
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
import {staffApi} from '../../api';
import {getServerUrl, setStaffUsername, setToken} from '../../utils/storage';
import LoginSuccessOverlay from './LoginSuccessOverlay';

export default function LoginPage({navigation}) {
    const {styles, colors, isDark} = useThemeStyles(createStyles);
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [showPassword, setShowPassword] = useState(false);
    const [focusedField, setFocusedField] = useState(null);
    const [errorMsg, setErrorMsg] = useState('');
    const [loading, setLoading] = useState(false);
    const [loginSuccess, setLoginSuccess] = useState(false);

    // 登录成功动画播放完成后进入主 tab
    useEffect(() => {
        if (!loginSuccess) {
            return undefined;
        }
        const timer = setTimeout(() => {
            navigation.replace('MainTabs');
        }, 1400);
        return () => clearTimeout(timer);
    }, [loginSuccess, navigation]);

    const notifyError = (title, message) => {
        setErrorMsg(message);
        Alert.alert(title, message);
    };

    const handleLogin = async () => {
        setErrorMsg('');
        if (!username.trim()) {
            notifyError('提示', '请输入账号');
            return;
        }
        if (!password) {
            notifyError('提示', '请输入密码');
            return;
        }

        setLoading(true);
        try {
            const res = await staffApi.login(username.trim(), password);
            // 兼容 { token } 与 { data: { token } } 两种返回结构
            const token = res?.token || res?.data?.token;
            if (!token) {
                notifyError('登录失败', '未获取到登录凭证');
                return;
            }
            setToken(token);
            setStaffUsername(
                res?.username || res?.data?.username || username.trim(),
            );
            Keyboard.dismiss();
            setLoginSuccess(true);
        } catch (e) {
            const msg = e?.message || '登录失败，请检查账号或密码';
            setErrorMsg(msg);
        } finally {
            setLoading(false);
        }
    };

    return (
        <KeyboardAvoidingView
            style={styles.container}
            behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        >
            <StatusBar barStyle={isDark ? 'light-content' : 'dark-content'} backgroundColor={colors.background} />

            {/* 背景柔和装饰光晕 */}
            <View style={styles.bgOrbTop} pointerEvents="none" />
            <View style={styles.bgOrbBottom} pointerEvents="none" />

            <ScrollView
                style={styles.scrollView}
                contentContainerStyle={styles.scrollContent}
                keyboardShouldPersistTaps="handled"
                showsVerticalScrollIndicator={false}
            >
                <View style={styles.card}>
                    {/* 顶部品牌与欢迎文案 */}
                    <View style={styles.header}>
                        <View style={styles.brandRow}>
                            <View style={styles.brandBadge}>
                                <Text style={styles.brandBadgeText}>易</Text>
                            </View>
                            <View style={styles.brandMeta}>
                                <Text style={styles.brandName}>易凡工作台</Text>
                                <Text style={styles.brandTag}>YIFAN MOBILE</Text>
                            </View>
                        </View>
                        <Text style={styles.title}>欢迎登录</Text>
                        <Text style={styles.subtitle}>输入您的账号与密码，进入厂区协同空间</Text>
                    </View>

                    {/* 表单区 */}
                    <View style={styles.form}>
                        <View style={styles.fieldGroup}>
                            <Text style={styles.label}>账号</Text>
                            <TextInput
                                style={[
                                    styles.input,
                                    focusedField === 'username' && styles.inputFocused,
                                ]}
                                placeholder="请输入账号"
                                placeholderTextColor={colors.hint}
                                value={username}
                                onChangeText={val => {
                                    setUsername(val);
                                    if (errorMsg) setErrorMsg('');
                                }}
                                onFocus={() => setFocusedField('username')}
                                onBlur={() => setFocusedField(null)}
                                autoCapitalize="none"
                                returnKeyType="next"
                                editable={!loading}
                            />
                        </View>

                        <View style={styles.fieldGroup}>
                            <Text style={styles.label}>密码</Text>
                            <View
                                style={[
                                    styles.passwordBox,
                                    focusedField === 'password' && styles.inputFocused,
                                ]}
                            >
                                <TextInput
                                    style={styles.passwordInput}
                                    placeholder="请输入密码"
                                    placeholderTextColor={colors.hint}
                                    value={password}
                                    onChangeText={val => {
                                        setPassword(val);
                                        if (errorMsg) setErrorMsg('');
                                    }}
                                    onFocus={() => setFocusedField('password')}
                                    onBlur={() => setFocusedField(null)}
                                    secureTextEntry={!showPassword}
                                    returnKeyType="done"
                                    onSubmitEditing={handleLogin}
                                    editable={!loading}
                                />
                                <TouchableOpacity
                                    style={styles.eyeButton}
                                    onPress={() => setShowPassword(prev => !prev)}
                                    activeOpacity={0.7}
                                >
                                    <Text style={styles.eyeText}>
                                        {showPassword ? '隐藏' : '显示'}
                                    </Text>
                                </TouchableOpacity>
                            </View>
                        </View>

                        {errorMsg ? (
                            <View style={styles.errorBox}>
                                <Text style={styles.errorText}>{errorMsg}</Text>
                            </View>
                        ) : null}

                        <TouchableOpacity
                            style={[styles.button, loading && styles.buttonDisabled]}
                            onPress={handleLogin}
                            activeOpacity={0.85}
                            disabled={loading}
                        >
                            {loading ? (
                                <ActivityIndicator color={colors.onPrimary} />
                            ) : (
                                <Text style={styles.buttonText}>登 录</Text>
                            )}
                        </TouchableOpacity>
                    </View>
                </View>

                <TouchableOpacity
                    accessibilityRole="button"
                    style={styles.serverButton}
                    disabled={loading || loginSuccess}
                    onPress={() => navigation.navigate('SettingsPage')}
                >
                    <Text style={styles.serverLink}>接口设置</Text>
                    <Text style={styles.serverAddress}>{getServerUrl()}</Text>
                </TouchableOpacity>
                <Text style={styles.footerTip}>内部协同平台 · 仅限授权员工登录使用</Text>
            </ScrollView>

            {loginSuccess ? <LoginSuccessOverlay /> : null}
        </KeyboardAvoidingView>
    );
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        width: '100%',
        height: '100%',
        backgroundColor: colors.background,
        overflow: 'hidden',
    },
    scrollView: {
        flex: 1,
    },
    bgOrbTop: {
        position: 'absolute',
        top: -110,
        right: -70,
        width: 260,
        height: 260,
        borderRadius: 130,
        backgroundColor: colors.primary + '22',
    },
    bgOrbBottom: {
        position: 'absolute',
        bottom: -120,
        left: -80,
        width: 280,
        height: 280,
        borderRadius: 140,
        backgroundColor: colors.primary + '18',
    },
    scrollContent: {
        flexGrow: 1,
        justifyContent: 'center',
        alignItems: 'center',
        paddingHorizontal: 20,
        paddingVertical: 32,
    },
    card: {
        width: '100%',
        maxWidth: 420,
        backgroundColor: colors.card,
        borderRadius: 22,
        paddingHorizontal: 26,
        paddingVertical: 30,
        borderWidth: 1,
        borderColor: colors.border,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 12},
        shadowOpacity: 0.08,
        shadowRadius: 28,
        elevation: 6,
    },
    header: {
        marginBottom: 26,
    },
    brandRow: {
        flexDirection: 'row',
        alignItems: 'center',
        marginBottom: 20,
    },
    brandBadge: {
        width: 42,
        height: 42,
        borderRadius: 13,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 6},
        shadowOpacity: 0.3,
        shadowRadius: 12,
        elevation: 4,
    },
    brandBadgeText: {
        fontSize: 20,
        fontWeight: '800',
        color: colors.onPrimary,
    },
    brandMeta: {
        marginLeft: 12,
    },
    brandName: {
        fontSize: 15,
        fontWeight: '700',
        color: colors.text,
    },
    brandTag: {
        marginTop: 2,
        fontSize: 10,
        fontWeight: '600',
        color: colors.muted,
        letterSpacing: 1.4,
    },
    title: {
        fontSize: 26,
        fontWeight: '700',
        color: colors.text,
        letterSpacing: 0.5,
    },
    subtitle: {
        marginTop: 6,
        fontSize: 13.5,
        color: colors.muted,
        lineHeight: 20,
    },
    form: {
        width: '100%',
    },
    fieldGroup: {
        marginBottom: 16,
    },
    label: {
        fontSize: 13,
        fontWeight: '600',
        color: colors.body,
        marginBottom: 8,
    },
    input: {
        height: 48,
        borderWidth: 1.2,
        borderColor: colors.outline,
        borderRadius: 12,
        paddingHorizontal: 14,
        fontSize: 15,
        color: colors.text,
        backgroundColor: colors.field,
    },
    passwordBox: {
        flexDirection: 'row',
        alignItems: 'center',
        height: 48,
        borderWidth: 1.2,
        borderColor: colors.outline,
        borderRadius: 12,
        backgroundColor: colors.field,
        paddingLeft: 14,
        paddingRight: 8,
    },
    passwordInput: {
        flex: 1,
        height: '100%',
        fontSize: 15,
        color: colors.text,
    },
    inputFocused: {
        borderColor: colors.accent,
        backgroundColor: colors.card,
    },
    eyeButton: {
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
    },
    eyeText: {
        fontSize: 12.5,
        fontWeight: '600',
        color: colors.accent,
    },
    errorBox: {
        marginBottom: 14,
        paddingHorizontal: 12,
        paddingVertical: 9,
        borderRadius: 10,
        backgroundColor: colors.dangerBg,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
    },
    errorText: {
        fontSize: 12.5,
        color: colors.danger,
    },
    button: {
        height: 50,
        borderRadius: 12,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        marginTop: 8,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 8},
        shadowOpacity: 0.3,
        shadowRadius: 16,
        elevation: 5,
    },
    buttonDisabled: {
        opacity: 0.65,
    },
    buttonText: {
        color: colors.onPrimary,
        fontSize: 16,
        fontWeight: '700',
        letterSpacing: 4,
    },
    serverButton: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'center',
        marginTop: 12,
        minHeight: 44,
        maxWidth: '100%',
    },
    serverLink: {fontSize: 13, color: colors.accent, fontWeight: '600'},
    serverAddress: {marginLeft: 8, fontSize: 12, color: colors.muted, flexShrink: 1},
    footerTip: {
        marginTop: 4,
        fontSize: 12,
        color: colors.hint,
    },
});
