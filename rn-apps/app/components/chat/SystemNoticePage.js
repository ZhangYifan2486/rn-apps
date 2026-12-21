/**
 * 系统通知页（独立 Stack 页面，不显示底部导航栏）
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useCallback, useState} from 'react';
import {
    ActivityIndicator,
    RefreshControl,
    ScrollView,
    StyleSheet,
    Text,
    TouchableOpacity,
    View,
} from 'react-native';
import {useFocusEffect} from '@react-navigation/native';
import {useSafeAreaInsets} from 'react-native-safe-area-context';
import {messageApi} from '../../api';
import {syncMessages} from '../../utils/messageCenter';
import {onRealtimeMessage} from '../../utils/realtime';

const formatTime = (value) => {
    if (!value) {
        return '';
    }
    const date = new Date(String(value).replace(' ', 'T'));
    if (Number.isNaN(date.getTime())) {
        return String(value).replace('T', ' ').slice(5, 16);
    }
    const pad = (num) => String(num).padStart(2, '0');
    const time = `${pad(date.getHours())}:${pad(date.getMinutes())}`;
    const now = new Date();
    if (
        date.getFullYear() === now.getFullYear() &&
        date.getMonth() === now.getMonth() &&
        date.getDate() === now.getDate()
    ) {
        return time;
    }
    return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${time}`;
};

export default function SystemNoticePage({navigation}) {
    const {styles, colors} = useThemeStyles(createStyles);
    const insets = useSafeAreaInsets();
    const [messages, setMessages] = useState([]);
    const [unread, setUnread] = useState(0);
    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState('');

    const loadMessages = useCallback(async (refresh = false) => {
        if (refresh) {
            setRefreshing(true);
        } else {
            setLoading(true);
        }
        setError('');
        try {
            await syncMessages({notify: false});
            const [page, unreadResult] = await Promise.all([
                messageApi.page({current: 1, size: 50}),
                messageApi.unreadCount(),
            ]);
            const records = Array.isArray(page?.records) ? page.records : [];
            setMessages(records);
            setUnread(Number(unreadResult?.unreadCount || 0));
        } catch (e) {
            setError(e?.message || '系统通知加载失败，请稍后重试');
        } finally {
            setLoading(false);
            setRefreshing(false);
        }
    }, []);

    // 进入页面时加载；页面聚焦期间收到系统通知推送即时刷新
    useFocusEffect(
        useCallback(() => {
            loadMessages();
            const offRealtime = onRealtimeMessage((event) => {
                if (event?.type === 'system_message') {
                    loadMessages();
                }
            });
            return () => offRealtime();
        }, [loadMessages]),
    );

    const handleMarkRead = async (msg) => {
        if (!msg || msg.read) {
            return;
        }
        try {
            await messageApi.markRead(msg.receiverId);
            setMessages((prev) =>
                prev.map((item) =>
                    item.receiverId === msg.receiverId
                        ? {...item, read: true}
                        : item,
                ),
            );
            setUnread((prev) => Math.max(0, prev - 1));
        } catch (e) {
            setError(e?.message || '标记已读失败，请稍后重试');
        }
    };

    const handleMarkAllRead = async () => {
        if (unread <= 0) {
            return;
        }
        try {
            await messageApi.markAllRead();
            setMessages((prev) => prev.map((item) => ({...item, read: true})));
            setUnread(0);
        } catch (e) {
            setError(e?.message || '全部已读操作失败，请稍后重试');
        }
    };

    return (
        <View style={styles.container}>
            <View style={[styles.header, {paddingTop: insets.top + 8}]}>
                <TouchableOpacity
                    style={styles.backButton}
                    onPress={() => navigation.goBack()}
                    activeOpacity={0.8}
                >
                    <Text style={styles.backText}>‹ 返回</Text>
                </TouchableOpacity>
                <View style={styles.titleWrap}>
                    <Text style={styles.title} numberOfLines={1}>
                        系统通知
                    </Text>
                    <Text style={styles.subtitle}>
                        {unread > 0 ? `${unread} 条未读` : '全部已读'}
                    </Text>
                </View>
                <TouchableOpacity
                    style={styles.actionButton}
                    onPress={handleMarkAllRead}
                    disabled={unread <= 0}
                    activeOpacity={0.8}
                >
                    <Text
                        style={[
                            styles.actionText,
                            unread <= 0 && styles.disabledText,
                        ]}
                    >
                        全部已读
                    </Text>
                </TouchableOpacity>
            </View>

            {error ? <Text style={styles.errorText}>{error}</Text> : null}

            <ScrollView
                style={styles.list}
                contentContainerStyle={[
                    styles.listContent,
                    !messages.length && styles.listContentEmpty,
                ]}
                refreshControl={
                    <RefreshControl
                        refreshing={refreshing}
                        onRefresh={() => loadMessages(true)}
                        tintColor={colors.accent}
                        colors={[colors.accent]}
                    />
                }
            >
                {loading && !messages.length ? (
                    <View style={styles.centerBox}>
                        <ActivityIndicator size="small" color={colors.accent} />
                        <Text style={styles.centerText}>正在读取通知…</Text>
                    </View>
                ) : null}
                {!loading && !messages.length ? (
                    <View style={styles.centerBox}>
                        <Text style={styles.emptyTitle}>暂无系统通知</Text>
                        <Text style={styles.centerText}>
                            管理员发送公告或通知后，会在这里显示
                        </Text>
                    </View>
                ) : null}
                {messages.map((msg) => (
                    <TouchableOpacity
                        key={msg.receiverId}
                        style={[
                            styles.noticeCard,
                            !msg.read && styles.noticeCardUnread,
                        ]}
                        onPress={() => handleMarkRead(msg)}
                        activeOpacity={0.85}
                    >
                        <View style={styles.noticeTopRow}>
                            <View style={styles.noticeTitleWrap}>
                                {!msg.read ? <View style={styles.unreadDot} /> : null}
                                <Text style={styles.noticeTitle} numberOfLines={1}>
                                    {msg.title || '系统消息'}
                                </Text>
                            </View>
                            <Text style={styles.noticeTime}>
                                {formatTime(msg.createdAt)}
                            </Text>
                        </View>
                        <Text style={styles.noticeContent}>{msg.content}</Text>
                        <Text style={styles.noticeState}>
                            {msg.read ? '已读' : '未读 · 点击标记已读'}
                        </Text>
                    </TouchableOpacity>
                ))}
            </ScrollView>
        </View>
    );
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: colors.background,
    },
    header: {
        flexDirection: 'row',
        alignItems: 'center',
        gap: 8,
        paddingHorizontal: 12,
        paddingBottom: 10,
        backgroundColor: colors.header,
    },
    backButton: {
        paddingVertical: 4,
        paddingRight: 4,
    },
    backText: {
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.headerLink,
    },
    titleWrap: {
        flex: 1,
        minWidth: 0,
    },
    title: {
        fontSize: 16,
        fontWeight: '700',
        color: '#efefef',
    },
    subtitle: {
        marginTop: 2,
        fontSize: 11,
        color: colors.hint,
    },
    actionButton: {
        paddingVertical: 6,
        paddingHorizontal: 6,
    },
    actionText: {
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.headerLink,
    },
    disabledText: {
        color: colors.muted,
    },
    errorText: {
        marginHorizontal: 14,
        marginTop: 8,
        fontSize: 12,
        color: colors.danger,
    },
    list: {
        flex: 1,
    },
    listContent: {
        paddingHorizontal: 12,
        paddingVertical: 12,
        paddingBottom: Math.max(24, 24),
        gap: 8,
    },
    listContentEmpty: {
        flexGrow: 1,
        justifyContent: 'center',
    },
    centerBox: {
        alignItems: 'center',
        paddingHorizontal: 24,
        paddingVertical: 20,
        gap: 8,
    },
    centerText: {
        fontSize: 12.5,
        color: colors.muted,
        lineHeight: 19,
        textAlign: 'center',
    },
    emptyTitle: {
        fontSize: 15,
        fontWeight: '800',
        color: colors.text,
    },
    noticeCard: {
        borderRadius: 14,
        borderWidth: 1,
        borderColor: colors.border,
        backgroundColor: colors.card,
        paddingHorizontal: 13,
        paddingVertical: 11,
    },
    noticeCardUnread: {
        borderColor: colors.accentBorder,
        backgroundColor: colors.field,
    },
    noticeTopRow: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 8,
    },
    noticeTitleWrap: {
        flex: 1,
        minWidth: 0,
        flexDirection: 'row',
        alignItems: 'center',
        gap: 6,
    },
    unreadDot: {
        width: 7,
        height: 7,
        borderRadius: 4,
        backgroundColor: colors.primary,
    },
    noticeTitle: {
        flex: 1,
        fontSize: 13.5,
        fontWeight: '800',
        color: colors.text,
    },
    noticeTime: {
        fontSize: 10.5,
        color: colors.hint,
    },
    noticeContent: {
        marginTop: 7,
        fontSize: 13,
        lineHeight: 20,
        color: colors.body,
    },
    noticeState: {
        marginTop: 8,
        fontSize: 10.5,
        fontWeight: '600',
        color: colors.accent,
    },
});
