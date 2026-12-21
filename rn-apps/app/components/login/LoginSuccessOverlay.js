/**
 * 登录成功过渡动画
 * 登录接口返回 token 后覆盖在登录页之上播放，同时登录页延迟跳转主界面。
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useEffect, useRef} from 'react';
import {Animated, Easing, StyleSheet, Text, View} from 'react-native';

export default function LoginSuccessOverlay() {
    const {styles} = useThemeStyles(createStyles);
    const overlayOpacity = useRef(new Animated.Value(0)).current;
    const badgeScale = useRef(new Animated.Value(0.4)).current;
    const ringScale = useRef(new Animated.Value(0.7)).current;
    const ringOpacity = useRef(new Animated.Value(0)).current;
    const textY = useRef(new Animated.Value(16)).current;
    const textOpacity = useRef(new Animated.Value(0)).current;

    useEffect(() => {
        Animated.parallel([
            Animated.timing(overlayOpacity, {
                toValue: 1,
                duration: 240,
                easing: Easing.out(Easing.quad),
                useNativeDriver: false,
            }),
            Animated.spring(badgeScale, {
                toValue: 1,
                friction: 5,
                tension: 80,
                useNativeDriver: false,
            }),
            Animated.sequence([
                Animated.delay(120),
                Animated.parallel([
                    Animated.timing(ringOpacity, {
                        toValue: 1,
                        duration: 240,
                        useNativeDriver: false,
                    }),
                    Animated.timing(ringScale, {
                        toValue: 1.9,
                        duration: 700,
                        easing: Easing.out(Easing.quad),
                        useNativeDriver: false,
                    }),
                ]),
            ]),
            Animated.sequence([
                Animated.delay(180),
                Animated.parallel([
                    Animated.timing(textOpacity, {
                        toValue: 1,
                        duration: 260,
                        useNativeDriver: false,
                    }),
                    Animated.timing(textY, {
                        toValue: 0,
                        duration: 300,
                        easing: Easing.out(Easing.cubic),
                        useNativeDriver: false,
                    }),
                ]),
            ]),
        ]).start();
    }, [overlayOpacity, badgeScale, ringScale, ringOpacity, textY, textOpacity]);

    return (
        <Animated.View style={[styles.overlay, {opacity: overlayOpacity}]} pointerEvents="auto">
            <View style={styles.orbTop} pointerEvents="none" />
            <View style={styles.orbBottom} pointerEvents="none" />
            <View style={styles.center}>
                <Animated.View
                    style={[styles.ring, {opacity: ringOpacity, transform: [{scale: ringScale}]}]}
                    pointerEvents="none"
                />
                <Animated.View style={[styles.badge, {transform: [{scale: badgeScale}]}]}>
                    <Text style={styles.check}>✓</Text>
                </Animated.View>
                <Animated.View
                    style={{alignItems: 'center', opacity: textOpacity, transform: [{translateY: textY}]}}
                >
                    <Text style={styles.title}>登录成功</Text>
                    <Text style={styles.subtitle}>欢迎回到易凡工作台</Text>
                </Animated.View>
            </View>
        </Animated.View>
    );
}

const createStyles = colors => StyleSheet.create({
    overlay: {
        ...StyleSheet.absoluteFillObject,
        zIndex: 20,
        elevation: 20,
        backgroundColor: colors.banner,
        justifyContent: 'center',
        alignItems: 'center',
        overflow: 'hidden',
    },
    orbTop: {
        position: 'absolute',
        top: -120,
        right: -80,
        width: 300,
        height: 300,
        borderRadius: 150,
        backgroundColor: 'rgba(255, 255, 255, 0.08)',
    },
    orbBottom: {
        position: 'absolute',
        bottom: -140,
        left: -100,
        width: 320,
        height: 320,
        borderRadius: 160,
        backgroundColor: 'rgba(255, 255, 255, 0.06)',
    },
    center: {
        alignItems: 'center',
        justifyContent: 'center',
    },
    ring: {
        position: 'absolute',
        top: -12,
        width: 108,
        height: 108,
        borderRadius: 54,
        borderWidth: 2,
        borderColor: 'rgba(255, 255, 255, 0.55)',
    },
    badge: {
        width: 84,
        height: 84,
        borderRadius: 42,
        backgroundColor: colors.card,
        justifyContent: 'center',
        alignItems: 'center',
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 10},
        shadowOpacity: 0.25,
        shadowRadius: 20,
        elevation: 12,
    },
    check: {
        fontSize: 42,
        fontWeight: '800',
        color: colors.accent,
        lineHeight: 48,
    },
    title: {
        marginTop: 30,
        fontSize: 24,
        fontWeight: '800',
        color: colors.bannerText,
        letterSpacing: 2,
    },
    subtitle: {
        marginTop: 8,
        fontSize: 13,
        color: colors.bannerMuted,
        letterSpacing: 1,
    },
});
