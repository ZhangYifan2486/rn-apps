/**
 * 一对一聊天会话页（独立 Stack 页面，不显示底部导航栏）
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useCallback, useRef, useState} from 'react';
import {
    ActivityIndicator,
    AppState,
    KeyboardAvoidingView,
    Platform,
    ScrollView,
    StyleSheet,
    Text,
    TextInput,
    TouchableOpacity,
    View,
} from 'react-native';
import {useFocusEffect} from '@react-navigation/native';
import {useSafeAreaInsets} from 'react-native-safe-area-context';
import {chatApi} from '../../api';
import {isRealtimeConnected, onRealtimeMessage} from '../../utils/realtime';

const POLL_INTERVAL = 2000;

const formatTime = (value) => {
    if (!value) {
        return '';
    }
    const date = new Date(String(value).replace(' ', 'T'));
    if (Number.isNaN(date.getTime())) {
        return String(value).replace('T', ' ').slice(5, 16);
    }
    const pad = (num) => String(num).padStart(2, '0');
    return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
        date.getHours(),
    )}:${pad(date.getMinutes())}`;
};

const avatarText = (name) => {
    const text = String(name || '?').trim();
    return text ? text.slice(0, 1) : '?';
};

export default function ChatRoomPage({route, navigation}) {
    const {styles, colors} = useThemeStyles(createStyles);
    const insets = useSafeAreaInsets();
    const conversation = route?.params?.conversation || null;
    const conversationId = conversation?.id;
    const peerName = conversation?.peerName || conversation?.peerUsername || '聊天';
    const peerSubtitle = conversation?.peerDept || conversation?.peerUsername || '';

    const [messages, setMessages] = useState([]);
    const [loading, setLoading] = useState(true);
    const [sending, setSending] = useState(false);
    const [error, setError] = useState('');
    const [input, setInput] = useState('');
    const scrollRef = useRef(null);
    // 已加载/已发送的最大消息 ID，用于增量轮询新消息
    const lastIdRef = useRef(0);
    const pollingRef = useRef(false);
    const sendingRef = useRef(false);

    const scrollToBottom = useCallback((animated = false) => {
        setTimeout(() => {
            scrollRef.current?.scrollToEnd({animated});
        }, 60);
    }, []);

    const loadMessages = useCallback(async (showLoading = true) => {
        if (!conversationId) {
            setLoading(false);
            return;
        }
        if (showLoading) {
            setLoading(true);
        }
        try {
            const rows = await chatApi.messages(conversationId, {size: 100});
            const list = Array.isArray(rows) ? rows : [];
            lastIdRef.current = list.reduce(
                (max, item) => Math.max(max, Number(item?.id) || 0),
                lastIdRef.current,
            );
            setMessages(list);
            setError('');
            scrollToBottom(false);
        } catch (e) {
            setError(e?.message || '消息加载失败，请稍后重试');
        } finally {
            if (showLoading) {
                setLoading(false);
            }
        }
    }, [conversationId, scrollToBottom]);

    // 合并新消息（去重、按 id 排序），返回是否真的有新增
    const mergeIncomingMessages = useCallback((incoming) => {
        const list = (Array.isArray(incoming) ? incoming : []).filter(
            (item) => item && item.id != null,
        );
        if (!list.length) {
            return false;
        }
        const currentLast = lastIdRef.current;
        const maxId = list.reduce(
            (max, item) => Math.max(max, Number(item.id) || 0),
            currentLast,
        );
        const hasNew = list.some((item) => (Number(item.id) || 0) > currentLast);
        lastIdRef.current = Math.max(currentLast, maxId);
        if (!hasNew) {
            return false;
        }
        setMessages((prev) => {
            const seen = new Set(prev.map((item) => item.id));
            const fresh = list.filter((item) => !seen.has(item.id));
            if (!fresh.length) {
                return prev;
            }
            return [...prev, ...fresh].sort(
                (a, b) => (Number(a.id) || 0) - (Number(b.id) || 0),
            );
        });
        return true;
    }, []);

    // 兜底增量轮询：WebSocket 未连接时才轮询（afterId 只拉新消息）
    const pollNewMessages = useCallback(async () => {
        if (
            !conversationId ||
            pollingRef.current ||
            sendingRef.current ||
            isRealtimeConnected()
        ) {
            return;
        }
        const afterId = lastIdRef.current;
        if (!afterId) {
            return;
        }
        pollingRef.current = true;
        try {
            const rows = await chatApi.messages(conversationId, {
                afterId,
                size: 100,
            });
            const list = Array.isArray(rows) ? rows : [];
            if (!list.length) {
                return;
            }
            if (mergeIncomingMessages(list)) {
                scrollToBottom(true);
            }
        } catch (e) {
            // 轮询失败静默忽略，避免打断当前会话
        } finally {
            pollingRef.current = false;
        }
    }, [conversationId, mergeIncomingMessages, scrollToBottom]);

    // 进入会话页时全量加载；聚焦期间通过 WebSocket 实时接收新消息，
    // WebSocket 不可用时每 2 秒增量轮询兜底；离开页面自动停止
    useFocusEffect(
        useCallback(() => {
            if (!conversationId) {
                setLoading(false);
                return undefined;
            }
            lastIdRef.current = 0;
            loadMessages(true);
            const offRealtime = onRealtimeMessage((event) => {
                if (
                    event?.type !== 'chat_message' ||
                    Number(event.conversationId) !== Number(conversationId) ||
                    !event.message
                ) {
                    return;
                }
                if (mergeIncomingMessages([event.message])) {
                    scrollToBottom(true);
                }
            });
            const timer = setInterval(() => {
                if (AppState.currentState === 'active') {
                    pollNewMessages();
                }
            }, POLL_INTERVAL);
            const appStateSub = AppState.addEventListener('change', (state) => {
                if (state === 'active') {
                    pollNewMessages();
                }
            });
            return () => {
                offRealtime();
                clearInterval(timer);
                appStateSub?.remove?.();
            };
        }, [
            conversationId,
            loadMessages,
            mergeIncomingMessages,
            pollNewMessages,
            scrollToBottom,
        ]),
    );

    const handleSend = async () => {
        const content = input.trim();
        if (!content || sending || !conversationId) {
            return;
        }
        setSending(true);
        sendingRef.current = true;
        setError('');
        try {
            const sent = await chatApi.sendMessage(conversationId, content);
            setInput('');
            if (sent?.id != null) {
                lastIdRef.current = Math.max(
                    lastIdRef.current,
                    Number(sent.id) || 0,
                );
            }
            setMessages((prev) =>
                prev.some((item) => item.id === sent.id) ? prev : [...prev, sent],
            );
            scrollToBottom(true);
        } catch (e) {
            setError(e?.message || '消息发送失败，请稍后重试');
        } finally {
            sendingRef.current = false;
            setSending(false);
        }
    };

    return (
        <KeyboardAvoidingView
            style={styles.container}
            behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        >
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
                        {peerName}
                    </Text>
                    {peerSubtitle ? (
                        <Text style={styles.subtitle} numberOfLines={1}>
                            {peerSubtitle}
                        </Text>
                    ) : null}
                </View>
                <TouchableOpacity
                    style={styles.refreshButton}
                    onPress={() => loadMessages(false)}
                    activeOpacity={0.8}
                >
                    <Text style={styles.refreshText}>刷新</Text>
                </TouchableOpacity>
            </View>

            {!conversationId ? (
                <View style={styles.centerBox}>
                    <Text style={styles.emptyTitle}>会话信息缺失</Text>
                    <TouchableOpacity
                        style={styles.backListButton}
                        onPress={() => navigation.goBack()}
                        activeOpacity={0.85}
                    >
                        <Text style={styles.backListText}>返回会话列表</Text>
                    </TouchableOpacity>
                </View>
            ) : (
                <>
                    {error ? <Text style={styles.errorText}>{error}</Text> : null}
                    <ScrollView
                        ref={scrollRef}
                        style={styles.body}
                        contentContainerStyle={[
                            styles.content,
                            !messages.length && styles.contentEmpty,
                        ]}
                        keyboardShouldPersistTaps="handled"
                    >
                        {loading && !messages.length ? (
                            <View style={styles.centerBox}>
                                <ActivityIndicator size="small" color={colors.accent} />
                                <Text style={styles.centerText}>正在读取消息…</Text>
                            </View>
                        ) : null}
                        {!loading && !messages.length ? (
                            <View style={styles.centerBox}>
                                <Text style={styles.emptyTitle}>还没有消息</Text>
                                <Text style={styles.centerText}>
                                    发一条消息，开始与{peerName}聊天吧
                                </Text>
                            </View>
                        ) : null}
                        {messages.map((msg) => (
                            <View
                                key={msg.id}
                                style={[
                                    styles.bubbleRow,
                                    msg.mine ? styles.bubbleRowMine : styles.bubbleRowPeer,
                                ]}
                            >
                                {!msg.mine ? (
                                    <View style={styles.peerAvatar}>
                                        <Text style={styles.peerAvatarText}>
                                            {avatarText(msg.senderName || msg.senderUsername)}
                                        </Text>
                                    </View>
                                ) : null}
                                <View
                                    style={[
                                        styles.bubble,
                                        msg.mine ? styles.bubbleMine : styles.bubblePeer,
                                    ]}
                                >
                                    <Text
                                        style={[
                                            styles.bubbleText,
                                            msg.mine ? styles.bubbleTextMine : styles.bubbleTextPeer,
                                        ]}
                                    >
                                        {msg.content}
                                    </Text>
                                    <Text
                                        style={[
                                            styles.bubbleTime,
                                            msg.mine ? styles.bubbleTimeMine : styles.bubbleTimePeer,
                                        ]}
                                    >
                                        {formatTime(msg.createdAt)}
                                    </Text>
                                </View>
                            </View>
                        ))}
                    </ScrollView>

                    <View
                        style={[
                            styles.composerRow,
                            {paddingBottom: Math.max(insets.bottom, 10)},
                        ]}
                    >
                        <TextInput
                            style={styles.composerInput}
                            value={input}
                            onChangeText={setInput}
                            placeholder="输入消息内容…"
                            placeholderTextColor={colors.hint}
                            maxLength={2000}
                            multiline
                            editable={!sending}
                        />
                        <TouchableOpacity
                            style={[
                                styles.sendButton,
                                (!input.trim() || sending) && styles.sendButtonDisabled,
                            ]}
                            disabled={!input.trim() || sending}
                            onPress={handleSend}
                            activeOpacity={0.85}
                        >
                            <Text style={styles.sendButtonText}>
                                {sending ? '发送中' : '发送'}
                            </Text>
                        </TouchableOpacity>
                    </View>
                </>
            )}
        </KeyboardAvoidingView>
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
    refreshButton: {
        paddingVertical: 6,
        paddingHorizontal: 6,
    },
    refreshText: {
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.headerLink,
    },
    errorText: {
        marginHorizontal: 14,
        marginTop: 8,
        fontSize: 12,
        color: colors.danger,
    },
    body: {
        flex: 1,
    },
    content: {
        paddingHorizontal: 12,
        paddingVertical: 12,
        gap: 10,
    },
    contentEmpty: {
        flexGrow: 1,
        justifyContent: 'center',
    },
    centerBox: {
        flex: 1,
        alignItems: 'center',
        justifyContent: 'center',
        paddingHorizontal: 24,
        paddingVertical: 24,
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
    backListButton: {
        marginTop: 8,
        borderRadius: 12,
        backgroundColor: colors.primary,
        paddingHorizontal: 16,
        paddingVertical: 9,
    },
    backListText: {
        fontSize: 13,
        fontWeight: '700',
        color: colors.onPrimary,
    },
    bubbleRow: {
        flexDirection: 'row',
        alignItems: 'flex-end',
        gap: 6,
    },
    bubbleRowMine: {
        justifyContent: 'flex-end',
    },
    bubbleRowPeer: {
        justifyContent: 'flex-start',
    },
    peerAvatar: {
        width: 28,
        height: 28,
        borderRadius: 10,
        backgroundColor: colors.tint,
        alignItems: 'center',
        justifyContent: 'center',
    },
    peerAvatarText: {
        fontSize: 11.5,
        fontWeight: '800',
        color: colors.accent,
    },
    bubble: {
        maxWidth: '76%',
        borderRadius: 14,
        paddingHorizontal: 11,
        paddingVertical: 8,
    },
    bubbleMine: {
        backgroundColor: colors.primary,
        borderBottomRightRadius: 4,
    },
    bubblePeer: {
        backgroundColor: colors.card,
        borderWidth: 1,
        borderColor: colors.border,
        borderBottomLeftRadius: 4,
    },
    bubbleText: {
        fontSize: 13.5,
        lineHeight: 20,
    },
    bubbleTextMine: {
        color: colors.onPrimary,
    },
    bubbleTextPeer: {
        color: colors.text,
    },
    bubbleTime: {
        marginTop: 5,
        fontSize: 9.5,
        alignSelf: 'flex-end',
    },
    bubbleTimeMine: {
        color: colors.onPrimaryMuted,
    },
    bubbleTimePeer: {
        color: colors.hint,
    },
    composerRow: {
        flexDirection: 'row',
        alignItems: 'flex-end',
        gap: 8,
        paddingHorizontal: 12,
        paddingTop: 9,
        backgroundColor: colors.card,
        borderTopWidth: 1,
        borderTopColor: colors.border,
    },
    composerInput: {
        flex: 1,
        minWidth: 0,
        minHeight: 38,
        maxHeight: 92,
        borderRadius: 19,
        borderWidth: 1,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        paddingHorizontal: 13,
        paddingVertical: 9,
        fontSize: 13.5,
        lineHeight: 19,
        color: colors.text,
    },
    sendButton: {
        height: 38,
        paddingHorizontal: 15,
        borderRadius: 19,
        backgroundColor: colors.primary,
        alignItems: 'center',
        justifyContent: 'center',
    },
    sendButtonDisabled: {
        opacity: 0.45,
    },
    sendButtonText: {
        fontSize: 13,
        fontWeight: '700',
        color: colors.onPrimary,
    },
});
