import React, {useEffect} from "react";
import {SafeAreaProvider, useSafeAreaInsets} from "react-native-safe-area-context";
import {Platform, StatusBar, View} from "react-native";
import NavigationService from './NavigationService';
import {createStackNavigator} from "@react-navigation/stack";
import {createBottomTabNavigator} from "@react-navigation/bottom-tabs";
import {useAppTheme} from '../utils/ThemeContext';
import {DefaultTheme, DarkTheme, NavigationContainer} from "@react-navigation/native";
import TabIcon from "../components/widget/TabIcon";
import IosNativeMainTabs from "./IosNativeMainTabs";

import TaskPage from "../components/task/TaskPage";
import AttendancePage from "../components/attendance/AttendancePage";
import FinancePage from "../components/finance/FinancePage";
import ChatPage from "../components/chat/ChatPage";
import ChatRoomPage from "../components/chat/ChatRoomPage";
import SystemNoticePage from "../components/chat/SystemNoticePage";
import MyPage from "../components/my/MyPage";
import SettingsPage from "../components/my/SettingsPage";
import SplashPage from "../components/splash/SplashPage";
import LoginPage from "../components/login/LoginPage";
import {startMessageSync} from "../utils/messageCenter";

// 堆叠导航
const Stack = createStackNavigator();
// 底部导航（Android 使用，保持原有自定义底栏不变）
const Tab = createBottomTabNavigator();

// Tab 导航：事务 / 考勤 / 财账 / 聊天 / 我的
function MainTabScreen() {
    const {colors} = useAppTheme();
    // Android 15+ 强制沉浸式：底栏需自行叠加系统导航栏安全区，才能贴合屏幕底部
    const insets = useSafeAreaInsets();
    const bottomInset = insets.bottom || 0;
    const barPaddingBottom = bottomInset > 0 ? bottomInset : 4;

    // 每次进入 App 主界面及从后台回到前台时，增量拉取站内消息并弹本地通知
    useEffect(() => startMessageSync(), []);

    // iOS：系统原生玻璃底栏（UITabBarController / 系统材质 + PNG 图标）
    if (Platform.OS === 'ios') {
        return <IosNativeMainTabs />;
    }

    // Android：使用自定义底栏
    return (
        <Tab.Navigator
            initialRouteName="TaskPage"
            screenOptions={{
                // 去掉顶部黑色标题栏，页面内容自行避让状态栏
                headerShown: false,
                sceneStyle: {
                    paddingTop: insets.top + 8,
                    backgroundColor: colors.background,
                },
                tabBarStyle: {
                    height: 54 + barPaddingBottom,
                    backgroundColor: colors.card,
                    borderTopColor: colors.border,
                    borderTopWidth: 1,
                    paddingTop: 2,
                    paddingBottom: barPaddingBottom,
                    elevation: 0,
                },
                tabBarActiveTintColor: colors.accent,
                tabBarInactiveTintColor: colors.hint,
                tabBarShowLabel: false,
                tabBarHideOnKeyboard: true,
            }}
        >
            <Tab.Screen
                name="TaskPage"
                component={TaskPage}
                options={{
                    title: '事务',
                    tabBarIcon: (props) => <TabIcon {...props} title="事务" />,
                }}
            />
            <Tab.Screen
                name="AttendancePage"
                component={AttendancePage}
                options={{
                    title: '考勤',
                    tabBarIcon: (props) => <TabIcon {...props} title="考勤" />,
                }}
            />
            <Tab.Screen
                name="FinancePage"
                component={FinancePage}
                options={{
                    title: '财账',
                    tabBarIcon: (props) => <TabIcon {...props} title="财账" />,
                }}
            />
            <Tab.Screen
                name="ChatPage"
                component={ChatPage}
                options={{
                    title: '聊天',
                    tabBarIcon: (props) => <TabIcon {...props} title="聊天" />,
                }}
            />
            <Tab.Screen
                name="MyPage"
                component={MyPage}
                options={{
                    title: '我的',
                    tabBarIcon: (props) => <TabIcon {...props} title="我的" />,
                }}
            />
        </Tab.Navigator>
    );
}

// 主屏幕组件
function MainStack() {
    return (
        <Stack.Navigator
            initialRouteName="SplashPage"
            screenOptions={{
                headerShown: false,
                cardStyle: { flex: 1, width: '100%', height: '100%' },
            }}
        >
            <Stack.Screen
                name="SplashPage"
                component={SplashPage}
                options={{ headerShown: false }}
            />
            <Stack.Screen
                name="LoginPage"
                component={LoginPage}
                options={{ headerShown: false }}
            />
            <Stack.Screen
                name="MainTabs"
                component={MainTabScreen}
                options={{ headerShown: false }}
            />
            <Stack.Screen name="SettingsPage" component={SettingsPage} />
            {/* 具体聊天会话页：独立 Stack 页面，不展示底部导航栏 */}
            <Stack.Screen
                name="ChatRoomPage"
                component={ChatRoomPage}
                options={{ headerShown: false }}
            />
            {/* 系统通知页：独立 Stack 页面，不展示底部导航栏 */}
            <Stack.Screen
                name="SystemNoticePage"
                component={SystemNoticePage}
                options={{ headerShown: false }}
            />
        </Stack.Navigator>
    );
}

// Tab 内页面为浅色背景，状态栏需用深色文字；其余带深色标题栏的页面保持浅色文字
const TAB_ROUTE_NAMES = [
    'MainTabs',
    'TaskPage',
    'AttendancePage',
    'FinancePage',
    'ChatPage',
    'MyPage',
];

// 导航
export default function AppNavigator() {
    const {colors, isDark} = useAppTheme();
    const navigationTheme = React.useMemo(() => {
        const base = isDark ? DarkTheme : DefaultTheme;
        return {
            ...base,
            colors: {...base.colors, primary: colors.accent, background: colors.background,
                card: colors.card, text: colors.text, border: colors.border},
        };
    }, [colors, isDark]);
    const navigationRef = React.useRef(null);
    const [routeName, setRouteName] = React.useState('SplashPage');

    // 导航器准备就绪时调用
    const onReady = () => {
        NavigationService.setNavigatorRef(navigationRef.current);
    };

    // 路由变化
    const onStateChange = (state) => {
        const currentRouteName = state?.routes?.[state.index]?.name;
        NavigationService.setCurrentRoute({ name: currentRouteName });
        setRouteName(currentRouteName);
    };

    const barStyle = !isDark && TAB_ROUTE_NAMES.includes(routeName)
        ? 'dark-content'
        : 'light-content';

    return (
        // 包裹安全区域
        <SafeAreaProvider style={{flex: 1}}>
            <StatusBar
                hidden={false}
                backgroundColor={'transparent'}
                translucent
                barStyle={barStyle}
            />
            <View style={{flex: 1, width: '100%', height: '100%'}}>
                <NavigationContainer
                    theme={navigationTheme}
                    ref={navigationRef}
                    onReady={onReady}
                    onStateChange={onStateChange}
                >
                    <MainStack />
                </NavigationContainer>
            </View>
        </SafeAreaProvider>
    );
}
