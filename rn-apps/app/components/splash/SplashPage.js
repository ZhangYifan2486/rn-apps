/**
 * 开屏页
 * 启动后检查本地是否存在 token：
 *  - 有 token  -> 进入主 tab 页
 *  - 无 token  -> 进入登录页
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useEffect} from 'react';
import {ActivityIndicator, StatusBar, StyleSheet, Text, View} from 'react-native';
import {hasToken} from '../../utils/storage';

export default function SplashPage({navigation}) {
    const {styles, colors} = useThemeStyles(createStyles);
    useEffect(() => {
        const timer = setTimeout(() => {
            navigation.replace(hasToken() ? 'MainTabs' : 'LoginPage');
        }, 1500);
        return () => clearTimeout(timer);
    }, [navigation]);

    return (
        <View style={styles.container}>
            <StatusBar barStyle="light-content" backgroundColor={colors.splash} />

            {/* 背景氛围光晕 */}
            <View style={styles.glowTop} pointerEvents="none" />
            <View style={styles.glowBottom} pointerEvents="none" />

            <View style={styles.centerCard}>
                <View style={styles.badge}>
                    <Text style={styles.badgeText}>易</Text>
                </View>
                <Text style={styles.logo}>易凡</Text>
                <Text style={styles.slogan}>厂区沟通，从这里开始</Text>

                <View style={styles.loadingRow}>
                    <ActivityIndicator size="small" color={colors.headerLink} />
                    <Text style={styles.loadingText}>正在进入工作台…</Text>
                </View>
            </View>

            <Text style={styles.footer}>YIFAN WORKSPACE</Text>
        </View>
    );
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        width: '100%',
        height: '100%',
        backgroundColor: colors.splash,
        justifyContent: 'center',
        alignItems: 'center',
        overflow: 'hidden',
        paddingHorizontal: 24,
    },
    glowTop: {
        position: 'absolute',
        top: -120,
        right: -80,
        width: 300,
        height: 300,
        borderRadius: 150,
        backgroundColor: colors.primary + '22',
    },
    glowBottom: {
        position: 'absolute',
        bottom: -140,
        left: -90,
        width: 320,
        height: 320,
        borderRadius: 160,
        backgroundColor: colors.primary + '18',
    },
    centerCard: {
        alignItems: 'center',
    },
    badge: {
        width: 72,
        height: 72,
        borderRadius: 22,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        marginBottom: 20,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 10},
        shadowOpacity: 0.45,
        shadowRadius: 20,
        elevation: 10,
    },
    badgeText: {
        fontSize: 34,
        fontWeight: '800',
        color: colors.onPrimary,
    },
    logo: {
        fontSize: 36,
        fontWeight: '700',
        color: '#f8fafc',
        letterSpacing: 6,
    },
    slogan: {
        marginTop: 10,
        fontSize: 14,
        color: '#94a3b8',
        letterSpacing: 1.5,
    },
    loadingRow: {
        flexDirection: 'row',
        alignItems: 'center',
        marginTop: 42,
        paddingHorizontal: 16,
        paddingVertical: 8,
        borderRadius: 999,
        backgroundColor: 'rgba(255, 255, 255, 0.06)',
        borderWidth: 1,
        borderColor: 'rgba(255, 255, 255, 0.08)',
    },
    loadingText: {
        marginLeft: 8,
        fontSize: 12,
        color: '#cbd5e1',
        letterSpacing: 0.5,
    },
    footer: {
        position: 'absolute',
        bottom: 32,
        fontSize: 11,
        fontWeight: '600',
        color: '#475569',
        letterSpacing: 3,
    },
});
