/**
 * iOS 26/27 风格浮空玻璃胶囊底部导航（仅 iOS 使用；Android 继续使用默认白底 TabBar）
 * - 悬浮圆角胶囊 + 半透明玻璃质感（高光描边、柔和投影）
 * - 选中项带浅色胶囊高亮，图标 + 文字沿用 TabIcon 的统一风格
 * - 键盘弹出时自动隐藏，避免遮挡输入
 */
import React, {useEffect, useState} from 'react';
import {
    Keyboard,
    Platform,
    StyleSheet,
    TouchableOpacity,
    View,
} from 'react-native';
import {useSafeAreaInsets} from 'react-native-safe-area-context';
import TabIcon from './TabIcon';

const CAPSULE_HEIGHT = 58;

export default function IosGlassTabBar({state, descriptors, navigation}) {
    const insets = useSafeAreaInsets();
    const [keyboardVisible, setKeyboardVisible] = useState(false);

    useEffect(() => {
        const showEvent = Platform.OS === 'ios' ? 'keyboardWillShow' : 'keyboardDidShow';
        const hideEvent = Platform.OS === 'ios' ? 'keyboardWillHide' : 'keyboardDidHide';
        const showSub = Keyboard.addListener(showEvent, () => setKeyboardVisible(true));
        const hideSub = Keyboard.addListener(hideEvent, () => setKeyboardVisible(false));
        return () => {
            showSub?.remove?.();
            hideSub?.remove?.();
        };
    }, []);

    if (keyboardVisible) {
        return null;
    }

    const bottomGap = Math.max((insets.bottom || 0) - 4, 10);

    return (
        <View
            pointerEvents="box-none"
            style={[styles.host, {paddingBottom: bottomGap}]}
        >
            <View style={styles.capsule}>
                {/* 玻璃高光层：顶部细高光 + 轻微内发光 */}
                <View pointerEvents="none" style={styles.glassHighlight} />
                {state.routes.map((route, index) => {
                    const {options} = descriptors[route.key];
                    const focused = state.index === index;
                    const label = options.title || route.name;
                    const onPress = () => {
                        const event = navigation.emit({
                            type: 'tabPress',
                            target: route.key,
                            canPreventDefault: true,
                        });
                        if (!focused && !event.defaultPrevented) {
                            navigation.navigate(route.name);
                        }
                    };
                    const onLongPress = () => {
                        navigation.emit({
                            type: 'tabLongPress',
                            target: route.key,
                        });
                    };
                    return (
                        <TouchableOpacity
                            key={route.key}
                            style={[styles.item, focused && styles.itemFocused]}
                            onPress={onPress}
                            onLongPress={onLongPress}
                            activeOpacity={0.82}
                            accessibilityRole="button"
                            accessibilityState={focused ? {selected: true} : {}}
                            accessibilityLabel={options.tabBarAccessibilityLabel || label}
                        >
                            <TabIcon focused={focused} title={label} />
                        </TouchableOpacity>
                    );
                })}
            </View>
        </View>
    );
}

const styles = StyleSheet.create({
    host: {
        paddingHorizontal: 14,
        paddingTop: 6,
        backgroundColor: '#f4f6fb',
    },
    capsule: {
        flexDirection: 'row',
        alignItems: 'center',
        height: CAPSULE_HEIGHT,
        paddingHorizontal: 6,
        borderRadius: CAPSULE_HEIGHT / 2,
        backgroundColor: 'rgba(255, 255, 255, 0.74)',
        borderWidth: 1,
        borderColor: 'rgba(255, 255, 255, 0.9)',
        shadowColor: '#0f172a',
        shadowOffset: {width: 0, height: 10},
        shadowOpacity: 0.16,
        shadowRadius: 18,
    },
    glassHighlight: {
        position: 'absolute',
        top: 1.5,
        left: 22,
        right: 22,
        height: 1,
        borderRadius: 1,
        backgroundColor: 'rgba(255, 255, 255, 0.95)',
    },
    item: {
        flex: 1,
        height: CAPSULE_HEIGHT - 14,
        marginHorizontal: 2,
        borderRadius: (CAPSULE_HEIGHT - 14) / 2,
        alignItems: 'center',
        justifyContent: 'center',
    },
    itemFocused: {
        backgroundColor: 'rgba(59, 130, 246, 0.13)',
        borderWidth: StyleSheet.hairlineWidth,
        borderColor: 'rgba(59, 130, 246, 0.22)',
    },
});

export {CAPSULE_HEIGHT};
