/**
 * 我的页
 * 展示当前登录职员信息（/api/staff/me），支持退出登录。
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useCallback, useEffect, useState} from 'react';
import {
    ActivityIndicator,
    Modal,
    ScrollView,
    StyleSheet,
    Text,
    TouchableOpacity,
    View,
} from 'react-native';
import Svg, {Circle, Path} from 'react-native-svg';
import {staffApi} from '../../api';
import {removeStaffUsername, removeToken} from '../../utils/storage';

const ROLE_LABEL = {
    '1': '部门负责人',
    '保安': '保安',
    employee: '职员',
    staff: '职员',
    admin: '管理员',
};

const maskIdNumber = idNumber => {
    if (!idNumber) {
        return '';
    }
    const value = String(idNumber);
    if (value.length < 8) {
        return value;
    }
    return `${value.slice(0, 4)}********${value.slice(-4)}`;
};

export default function MyPage({navigation}) {
    const {styles, colors} = useThemeStyles(createStyles);
    const [profile, setProfile] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [confirmVisible, setConfirmVisible] = useState(false);
    const [loggingOut, setLoggingOut] = useState(false);

    const fetchProfile = useCallback(async () => {
        setLoading(true);
        setError('');
        try {
            const me = await staffApi.me();
            setProfile(me || null);
        } catch (e) {
            setError(e?.message || '个人信息加载失败');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        fetchProfile();
    }, [fetchProfile]);

    const handleLogout = async () => {
        setLoggingOut(true);
        try {
            await staffApi.logout();
        } catch (e) {
            // 无论后端是否成功，都清理本地会话
        }
        removeToken();
        removeStaffUsername();
        setLoggingOut(false);
        setConfirmVisible(false);

        const parent = navigation.getParent ? navigation.getParent() : null;
        if (parent && parent.reset) {
            parent.reset({index: 0, routes: [{name: 'LoginPage'}]});
        } else if (navigation.reset) {
            navigation.reset({index: 0, routes: [{name: 'LoginPage'}]});
        } else {
            navigation.navigate('LoginPage');
        }
    };

    const displayName = profile?.name || profile?.username || '未获取到姓名';
    const avatarText = displayName && displayName !== '未获取到姓名' ? displayName.slice(0, 1) : '易';
    const roleText = profile?.role ? ROLE_LABEL[profile.role] || profile.role : '职员';

    const infoRows = [
        {label: '用户名', value: profile?.username},
        {label: '部门', value: profile?.dept},
        {label: '手机号', value: profile?.phone},
        {label: '身份证号', value: maskIdNumber(profile?.idNumber)},
        {label: '车牌号', value: profile?.car},
    ].filter(row => row.value);

    return (
        <View style={styles.container}>
            <View style={styles.fixedHeader}>
                {/* 个人信息卡 */}
                <View style={styles.profileCard}>
                    <View style={styles.avatar}>
                        <Text style={styles.avatarText}>{avatarText}</Text>
                    </View>
                    <View style={styles.profileMeta}>
                        <Text style={styles.name} numberOfLines={1}>
                            {displayName}
                        </Text>
                        <View style={styles.roleRow}>
                            <View style={styles.roleBadge}>
                                <Text style={styles.roleBadgeText}>{roleText}</Text>
                            </View>
                            {profile?.dept ? (
                                <Text style={styles.deptText} numberOfLines={1}>
                                    {profile.dept}
                                </Text>
                            ) : null}
                        </View>
                    </View>
                </View>

            </View>
            <ScrollView
                style={styles.scroll}
                contentContainerStyle={styles.content}
                showsVerticalScrollIndicator={false}
            >
                {loading ? (
                    <View style={styles.loadingBox}>
                        <ActivityIndicator color={colors.accent} />
                        <Text style={styles.loadingText}>正在加载个人信息…</Text>
                    </View>
                ) : error ? (
                    <View style={styles.errorBox}>
                        <Text style={styles.errorText}>{error}</Text>
                        <TouchableOpacity
                            style={styles.retryButton}
                            onPress={fetchProfile}
                            activeOpacity={0.8}
                        >
                            <Text style={styles.retryText}>重新加载</Text>
                        </TouchableOpacity>
                    </View>
                ) : (
                    <View style={styles.infoCard}>
                        <Text style={styles.infoTitle}>基本信息</Text>
                        {infoRows.length === 0 ? (
                            <Text style={styles.emptyInfo}>暂无更多个人信息</Text>
                        ) : (
                            infoRows.map((row, index) => (
                                <View
                                    key={row.label}
                                    style={[
                                        styles.infoRow,
                                        index === infoRows.length - 1 && styles.infoRowLast,
                                    ]}
                                >
                                    <Text style={styles.infoLabel}>{row.label}</Text>
                                    <Text style={styles.infoValue} numberOfLines={1}>
                                        {row.value}
                                    </Text>
                                </View>
                            ))
                        )}
                    </View>
                )}

                <TouchableOpacity
                    accessibilityRole="button"
                    accessibilityLabel="设置，主题与接口地址"
                    style={styles.settingsButton}
                    onPress={() => navigation.navigate('SettingsPage')}
                    activeOpacity={0.8}
                >
                    <Svg width={20} height={20} viewBox="0 0 24 24" fill="none"
                         stroke={colors.accent} strokeWidth={1.8} strokeLinecap="round">
                        <Path d="M3 7h4m6 0h8M3 17h8m6 0h4" />
                        <Circle cx={10} cy={7} r={3} />
                        <Circle cx={14} cy={17} r={3} />
                    </Svg>
                    <Text style={styles.settingsTitle}>设置</Text>
                    <Text style={styles.settingsHint}>主题 · 接口地址</Text>
                    <Text style={styles.chevron}>›</Text>
                </TouchableOpacity>

                <TouchableOpacity
                    style={styles.logoutButton}
                    onPress={() => setConfirmVisible(true)}
                    activeOpacity={0.85}
                >
                    <Text style={styles.logoutButtonText}>退出登录</Text>
                </TouchableOpacity>

                <Text style={styles.footerTip}>易凡工作台 · 移动端</Text>
            </ScrollView>

            {/* 退出登录确认 */}
            <Modal
                visible={confirmVisible}
                transparent
                animationType="fade"
                onRequestClose={() => !loggingOut && setConfirmVisible(false)}
            >
                <View style={styles.modalMask}>
                    <View style={styles.modalCard}>
                        <Text style={styles.modalTitle}>退出登录</Text>
                        <Text style={styles.modalDesc}>
                            退出后需要重新输入账号和密码登录，确定退出吗？
                        </Text>
                        <View style={styles.modalActionRow}>
                            <TouchableOpacity
                                style={[styles.modalButton, styles.modalCancel]}
                                onPress={() => setConfirmVisible(false)}
                                disabled={loggingOut}
                                activeOpacity={0.8}
                            >
                                <Text style={styles.modalCancelText}>取消</Text>
                            </TouchableOpacity>
                            <TouchableOpacity
                                style={[
                                    styles.modalButton,
                                    styles.modalConfirm,
                                    loggingOut && {opacity: 0.65},
                                ]}
                                onPress={handleLogout}
                                disabled={loggingOut}
                                activeOpacity={0.85}
                            >
                                {loggingOut ? (
                                    <ActivityIndicator size="small" color="#ffffff" />
                                ) : (
                                    <Text style={styles.modalConfirmText}>退出登录</Text>
                                )}
                            </TouchableOpacity>
                        </View>
                    </View>
                </View>
            </Modal>
        </View>
    );
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: colors.background,
    },
    scroll: {
        flex: 1,
    },
    fixedHeader: {
        paddingHorizontal: 12,
        paddingTop: 10,
    },
    content: {
        paddingHorizontal: 12,
        paddingBottom: 18,
    },
    profileCard: {
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: colors.banner,
        borderRadius: 14,
        padding: 12,
        marginBottom: 10,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 5},
        shadowOpacity: 0.22,
        shadowRadius: 10,
        elevation: 3,
    },
    avatar: {
        width: 48,
        height: 48,
        borderRadius: 24,
        backgroundColor: 'rgba(255, 255, 255, 0.22)',
        borderWidth: 1.5,
        borderColor: 'rgba(255, 255, 255, 0.5)',
        justifyContent: 'center',
        alignItems: 'center',
    },
    avatarText: {
        fontSize: 20,
        fontWeight: '800',
        color: colors.bannerText,
    },
    profileMeta: {
        flex: 1,
        marginLeft: 10,
    },
    name: {
        fontSize: 17,
        fontWeight: '800',
        color: colors.bannerText,
    },
    roleRow: {
        flexDirection: 'row',
        alignItems: 'center',
        marginTop: 5,
    },
    roleBadge: {
        paddingHorizontal: 7,
        paddingVertical: 2,
        borderRadius: 999,
        backgroundColor: 'rgba(255, 255, 255, 0.22)',
    },
    roleBadgeText: {
        fontSize: 10.5,
        fontWeight: '700',
        color: colors.bannerText,
    },
    deptText: {
        flex: 1,
        marginLeft: 6,
        fontSize: 11.5,
        color: colors.bannerMuted,
    },
    loadingBox: {
        paddingVertical: 24,
        alignItems: 'center',
        backgroundColor: colors.card,
        borderRadius: 12,
        borderWidth: 1,
        borderColor: colors.border,
    },
    loadingText: {
        marginTop: 8,
        fontSize: 12,
        color: colors.muted,
    },
    errorBox: {
        padding: 12,
        borderRadius: 12,
        backgroundColor: colors.dangerBg,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
    },
    errorText: {
        fontSize: 12,
        color: colors.danger,
    },
    retryButton: {
        alignSelf: 'flex-start',
        marginTop: 8,
        paddingHorizontal: 10,
        paddingVertical: 5,
        borderRadius: 7,
        backgroundColor: colors.card,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
    },
    retryText: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.danger,
    },
    infoCard: {
        backgroundColor: colors.card,
        borderRadius: 12,
        paddingHorizontal: 12,
        paddingVertical: 9,
        borderWidth: 1,
        borderColor: colors.border,
    },
    infoTitle: {
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.text,
        marginBottom: 2,
    },
    infoRow: {
        flexDirection: 'row',
        justifyContent: 'space-between',
        alignItems: 'center',
        paddingVertical: 7,
        borderBottomWidth: 1,
        borderBottomColor: colors.subtle,
    },
    infoRowLast: {
        borderBottomWidth: 0,
    },
    infoLabel: {
        fontSize: 12.5,
        color: colors.muted,
    },
    infoValue: {
        flex: 1,
        marginLeft: 12,
        fontSize: 12.5,
        fontWeight: '600',
        color: colors.text,
        textAlign: 'right',
    },
    emptyInfo: {
        marginTop: 5,
        fontSize: 12,
        color: colors.hint,
    },
    settingsButton: {
        marginTop: 10,
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: colors.card,
        borderRadius: 12,
        paddingHorizontal: 12,
        minHeight: 50,
        borderWidth: 1,
        borderColor: colors.border,
    },
    settingsTitle: {
        flex: 1,
        marginLeft: 9,
        fontSize: 14,
        fontWeight: '600',
        color: colors.text,
    },
    settingsHint: {fontSize: 12.5, color: colors.muted},
    chevron: {fontSize: 22, marginLeft: 9, color: colors.hint},
    logoutButton: {
        height: 38,
        marginTop: 14,
        borderRadius: 10,
        backgroundColor: colors.card,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
        justifyContent: 'center',
        alignItems: 'center',
    },
    logoutButtonText: {
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.danger,
    },
    footerTip: {
        marginTop: 10,
        fontSize: 11,
        color: colors.hint,
        textAlign: 'center',
    },
    modalMask: {
        flex: 1,
        backgroundColor: 'rgba(15, 23, 42, 0.45)',
        justifyContent: 'center',
        alignItems: 'center',
        paddingHorizontal: 22,
    },
    modalCard: {
        width: '100%',
        maxWidth: 380,
        backgroundColor: colors.card,
        borderRadius: 18,
        padding: 20,
    },
    modalTitle: {
        fontSize: 17,
        fontWeight: '700',
        color: colors.text,
    },
    modalDesc: {
        marginTop: 8,
        fontSize: 13,
        color: colors.muted,
        lineHeight: 20,
    },
    modalActionRow: {
        flexDirection: 'row',
        marginTop: 20,
    },
    modalButton: {
        flex: 1,
        height: 44,
        borderRadius: 11,
        justifyContent: 'center',
        alignItems: 'center',
    },
    modalCancel: {
        backgroundColor: colors.subtle,
        marginRight: 10,
    },
    modalConfirm: {
        backgroundColor: '#dc2626',
    },
    modalCancelText: {
        fontSize: 14,
        fontWeight: '600',
        color: colors.secondary,
    },
    modalConfirmText: {
        fontSize: 14,
        fontWeight: '700',
        color: '#ffffff',
    },
});
