/**
 * iOS 系统原生底部导航（仅 iOS 打包时引用）
 * - 使用 react-native-bottom-tabs：底层为系统原生 UITabBarController / SwiftUI TabView
 * - 毛玻璃/玻璃材质完全由系统提供（iOS 26+ 自动使用系统 Liquid Glass，旧系统使用系统材质）
 * - 图标使用 PNG 模板图标，不再使用 SVG 组件
 * - Android 端保持 AppNavigator 中原有的自定义底栏，不引用本文件
 */
import React from 'react';
import {useAppTheme} from '../utils/ThemeContext';
import {StyleSheet, View} from 'react-native';
import {createNativeBottomTabNavigator} from '@bottom-tabs/react-navigation';
import {useBottomTabBarHeight} from 'react-native-bottom-tabs';
import {useSafeAreaInsets} from 'react-native-safe-area-context';

import TaskPage from '../components/task/TaskPage';
import AttendancePage from '../components/attendance/AttendancePage';
import FinancePage from '../components/finance/FinancePage';
import ChatPage from '../components/chat/ChatPage';
import MyPage from '../components/my/MyPage';

const Tab = createNativeBottomTabNavigator();

// 原生底栏悬浮在页面之上：按系统测量的底栏高度预留底部空间，
// 避免列表末项、底部悬浮按钮（FAB）被原生底栏遮挡
const withTabBarInset = (ScreenComponent) => {
    const WrappedScreen = (props) => {
        const tabBarHeight = useBottomTabBarHeight();
        return (
            <View style={[styles.screenWrap, {paddingBottom: tabBarHeight}]}>
                <ScreenComponent {...props} />
            </View>
        );
    };
    WrappedScreen.displayName = `WithTabBarInset(${
        ScreenComponent.displayName || ScreenComponent.name || 'Screen'
    })`;
    return WrappedScreen;
};

const TaskTab = withTabBarInset(TaskPage);
const AttendanceTab = withTabBarInset(AttendancePage);
const FinanceTab = withTabBarInset(FinancePage);
const ChatTab = withTabBarInset(ChatPage);
const MyTab = withTabBarInset(MyPage);

// 原生底栏图标（72×72 透明 PNG，跟随主题着色）
const TAB_ICONS = {
    TaskPage: require('../assets/tab-icons/tasks.png'),
    AttendancePage: require('../assets/tab-icons/attendance.png'),
    FinancePage: require('../assets/tab-icons/finance.png'),
    ChatPage: require('../assets/tab-icons/chat.png'),
    MyPage: require('../assets/tab-icons/profile.png'),
};

const tabOptions = (routeName, title) => ({
    title,
    tabBarLabel: title,
    tabBarIcon: () => TAB_ICONS[routeName],
    tabBarIconRenderingMode: 'automatic',
});

export default function IosNativeMainTabs() {
    const {colors, isDark} = useAppTheme();
    const insets = useSafeAreaInsets();

    return (
        <Tab.Navigator
            initialRouteName="TaskPage"
            tabBarActiveTintColor={colors.accent}
            tabBarInactiveTintColor={colors.hint}
            tabBarStyle={isDark ? {backgroundColor: colors.card} : undefined}
            labeled
            screenOptions={{
                // 与原有布局保持一致的状态栏避让；背景交给系统原生底栏处理
                sceneStyle: {
                    paddingTop: insets.top + 8,
                    backgroundColor: colors.background,
                },
            }}
        >
            <Tab.Screen
                name="TaskPage"
                component={TaskTab}
                options={tabOptions('TaskPage', '事务')}
            />
            <Tab.Screen
                name="AttendancePage"
                component={AttendanceTab}
                options={tabOptions('AttendancePage', '考勤')}
            />
            <Tab.Screen
                name="FinancePage"
                component={FinanceTab}
                options={tabOptions('FinancePage', '财账')}
            />
            <Tab.Screen
                name="ChatPage"
                component={ChatTab}
                options={tabOptions('ChatPage', '聊天')}
            />
            <Tab.Screen
                name="MyPage"
                component={MyTab}
                options={tabOptions('MyPage', '我的')}
            />
        </Tab.Navigator>
    );
}

const styles = StyleSheet.create({
    screenWrap: {
        flex: 1,
    },
});
