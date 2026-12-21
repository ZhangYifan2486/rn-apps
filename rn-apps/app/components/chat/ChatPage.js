/**
 * 聊天页（Tab）
 * 主视图：会话列表（系统通知 + 一对一会话）。
 * 右下角圆形加号：选择职员发起聊天，并跳转独立 Stack 会话页 ChatRoomPage。
 * 系统通知：跳转独立 Stack 页面 SystemNoticePage。
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useCallback, useState} from 'react';
import {
    ActivityIndicator,
    AppState,
    Modal,
    RefreshControl,
    ScrollView,
    StyleSheet,
    Text,
    TextInput,
    TouchableOpacity,
    View,
} from 'react-native';
import {useFocusEffect} from '@react-navigation/native';
import {chatApi, messageApi} from '../../api';
import {isRealtimeConnected, onRealtimeMessage} from '../../utils/realtime';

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

const avatarText = (name) => {
    const text = String(name || '?').trim();
    return text ? text.slice(0, 1) : '?';
};

export default function ChatPage({navigation}) {
    const {styles, colors} = useThemeStyles(createStyles);
    // 会话列表
    const [conversations, setConversations] = useState([]);
    const [convLoading, setConvLoading] = useState(true);
    const [convRefreshing, setConvRefreshing] = useState(false);
    const [convError, setConvError] = useState('');

    // 发起聊天：联系人选择弹窗
    const [contactVisible, setContactVisible] = useState(false);
    const [contacts, setContacts] = useState([]);
    const [contactKeyword, setContactKeyword] = useState('');
    const [contactLoading, setContactLoading] = useState(false);
    const [contactError, setContactError] = useState('');
    const [contactStarting, setContactStarting] = useState(false);

    // 系统通知入口摘要
    const [sysUnread, setSysUnread] = useState(0);
    const [sysPreview, setSysPreview] = useState(null);

    const loadConversations = useCallback(async (refresh = false, silent = false) => {
        if (silent) {
            // 后台静默刷新：不显示 loading，不因偶发失败覆盖已有列表
        } else if (refresh) {
            setConvRefreshing(true);
        } else {
            setConvLoading(true);
        }
        if (!silent) {
            setConvError('');
        }
        try {
            const rows = await chatApi.conversations();
            setConversations(Array.isArray(rows) ? rows : []);
        } catch (e) {
            if (!silent) {
                setConvError(e?.message || '会话列表加载失败，请稍后重试');
            }
        } finally {
            if (!silent) {
                setConvLoading(false);
                setConvRefreshing(false);
            }
        }
    }, []);

    const loadSystemSummary = useCallback(async () => {
        try {
            const [page, unread] = await Promise.all([
                messageApi.page({current: 1, size: 1}),
                messageApi.unreadCount(),
            ]);
            const records = Array.isArray(page?.records) ? page.records : [];
            setSysPreview(records[0] || null);
            setSysUnread(Number(unread?.unreadCount || 0));
        } catch (e) {
            // 系统通知摘要失败不干扰会话列表
        }
    }, []);

    // 每次回到聊天 Tab（包括从会话页/系统通知页返回）时刷新列表与未读状态；
    // 停留期间 WebSocket 推送到达立即静默刷新，WebSocket 未连接时每 3 秒轮询兜底
    useFocusEffect(
        useCallback(() => {
            loadConversations();
            loadSystemSummary();
            const refreshSilently = () => {
                loadConversations(false, true);
                loadSystemSummary();
            };
            const offRealtime = onRealtimeMessage((event) => {
                if (
                    event?.type === 'chat_message' ||
                    event?.type === 'system_message'
                ) {
                    refreshSilently();
                }
            });
            const timer = setInterval(() => {
                if (AppState.currentState === 'active' && !isRealtimeConnected()) {
                    refreshSilently();
                }
            }, 3000);
            const appStateSub = AppState.addEventListener('change', (state) => {
                if (state === 'active') {
                    loadConversations(false, true);
                    loadSystemSummary();
                }
            });
            return () => {
                offRealtime();
                clearInterval(timer);
                appStateSub?.remove?.();
            };
        }, [loadConversations, loadSystemSummary]),
    );

    const openContactPicker = async () => {
        setContactVisible(true);
        setContactKeyword('');
        setContactError('');
        if (contacts.length) {
            return;
        }
        setContactLoading(true);
        try {
            const rows = await chatApi.contacts();
            setContacts(Array.isArray(rows) ? rows : []);
        } catch (e) {
            setContactError(e?.message || '联系人加载失败，请稍后重试');
        } finally {
            setContactLoading(false);
        }
    };

    const filteredContacts = contacts.filter((contact) => {
        const keyword = contactKeyword.trim().toLowerCase();
        if (!keyword) {
            return true;
        }
        return [contact.name, contact.username, contact.dept]
            .filter(Boolean)
            .some((value) => String(value).toLowerCase().includes(keyword));
    });

    const openConversation = (conversation) => {
        navigation.navigate('ChatRoomPage', {conversation});
    };

    const handleSelectContact = async (contact) => {
        if (contactStarting) {
            return;
        }
        setContactStarting(true);
        setContactError('');
        try {
            const conversation = await chatApi.startConversation(contact.username);
            setContactVisible(false);
            openConversation(conversation);
        } catch (e) {
            setContactError(e?.message || '发起聊天失败，请稍后重试');
        } finally {
            setContactStarting(false);
        }
    };

    return (
        <View style={styles.container}>
            {convError ? <Text style={styles.errorText}>{convError}</Text> : null}

            <View style={styles.fixedNotice}>
                <TouchableOpacity
                    style={styles.conversationRow}
                    onPress={() => navigation.navigate('SystemNoticePage')}
                    activeOpacity={0.85}
                >
                    <View style={[styles.avatar, styles.systemAvatar]}>
                        <Text style={styles.avatarText}>系</Text>
                    </View>
                    <View style={styles.conversationMain}>
                        <View style={styles.conversationTopRow}>
                            <Text style={styles.conversationName}>系统通知</Text>
                            <Text style={styles.conversationTime}>
                                {sysPreview ? formatTime(sysPreview.createdAt) : ''}
                            </Text>
                        </View>
                        <View style={styles.conversationBottomRow}>
                            <Text style={styles.conversationPreview} numberOfLines={1}>
                                {sysPreview ? sysPreview.content : '暂无系统通知'}
                            </Text>
                            {sysUnread > 0 ? (
                                <View style={styles.unreadBadge}>
                                    <Text style={styles.unreadBadgeText}>
                                        {sysUnread > 99 ? '99+' : sysUnread}
                                    </Text>
                                </View>
                            ) : null}
                        </View>
                    </View>
                </TouchableOpacity>

            </View>
            <ScrollView
                style={styles.list}
                contentContainerStyle={styles.listContent}
                refreshControl={
                    <RefreshControl
                        refreshing={convRefreshing}
                        onRefresh={() => {
                            loadConversations(true);
                            loadSystemSummary();
                        }}
                        tintColor={colors.accent}
                        colors={[colors.accent]}
                    />
                }
            >
                {convLoading && !conversations.length ? (
                    <View style={styles.centerBox}>
                        <ActivityIndicator size="small" color={colors.accent} />
                        <Text style={styles.centerText}>正在读取会话…</Text>
                    </View>
                ) : null}

                {!convLoading && !conversations.length ? (
                    <View style={styles.centerBox}>
                        <Text style={styles.emptyTitle}>暂无会话</Text>
                        <Text style={styles.centerText}>
                            点击右下角 + 选择一位同事发起聊天
                        </Text>
                    </View>
                ) : null}

                {conversations.map((conversation) => (
                    <TouchableOpacity
                        key={conversation.id}
                        style={styles.conversationRow}
                        onPress={() => openConversation(conversation)}
                        activeOpacity={0.85}
                    >
                        <View style={styles.avatar}>
                            <Text style={styles.avatarText}>
                                {avatarText(conversation.peerName || conversation.peerUsername)}
                            </Text>
                        </View>
                        <View style={styles.conversationMain}>
                            <View style={styles.conversationTopRow}>
                                <Text style={styles.conversationName} numberOfLines={1}>
                                    {conversation.peerName || conversation.peerUsername}
                                    {conversation.peerDept ? (
                                        <Text style={styles.conversationDept}>
                                            {' '}
                                            · {conversation.peerDept}
                                        </Text>
                                    ) : null}
                                </Text>
                                <Text style={styles.conversationTime}>
                                    {formatTime(conversation.lastMessageAt)}
                                </Text>
                            </View>
                            <View style={styles.conversationBottomRow}>
                                <Text
                                    style={styles.conversationPreview}
                                    numberOfLines={1}
                                >
                                    {conversation.lastMessage || '暂无消息，点击开始聊天'}
                                </Text>
                                {Number(conversation.unreadCount) > 0 ? (
                                    <View style={styles.unreadBadge}>
                                        <Text style={styles.unreadBadgeText}>
                                            {conversation.unreadCount > 99
                                                ? '99+'
                                                : conversation.unreadCount}
                                        </Text>
                                    </View>
                                ) : null}
                            </View>
                        </View>
                    </TouchableOpacity>
                ))}
            </ScrollView>

            {/* 右下角圆形加号：发起聊天 */}
            <TouchableOpacity
                style={styles.fab}
                onPress={openContactPicker}
                activeOpacity={0.85}
                accessibilityLabel="发起聊天"
            >
                <Text style={styles.fabText}>＋</Text>
            </TouchableOpacity>

            {/* 选择职员发起聊天 */}
            <Modal
                visible={contactVisible}
                transparent
                animationType="slide"
                onRequestClose={() => setContactVisible(false)}
            >
                <View style={styles.modalMask}>
                    <View style={styles.modalSheet}>
                        <View style={styles.modalHeader}>
                            <Text style={styles.modalTitle}>发起聊天</Text>
                            <TouchableOpacity
                                onPress={() => setContactVisible(false)}
                                activeOpacity={0.8}
                            >
                                <Text style={styles.modalClose}>关闭</Text>
                            </TouchableOpacity>
                        </View>
                        <TextInput
                            style={styles.searchInput}
                            value={contactKeyword}
                            onChangeText={setContactKeyword}
                            placeholder="搜索姓名 / 用户名 / 部门"
                            placeholderTextColor={colors.hint}
                        />
                        {contactError ? (
                            <Text style={styles.errorText}>{contactError}</Text>
                        ) : null}
                        <ScrollView
                            style={styles.contactScroll}
                            contentContainerStyle={styles.contactList}
                            keyboardShouldPersistTaps="handled"
                        >
                            {contactLoading ? (
                                <View style={styles.centerBox}>
                                    <ActivityIndicator size="small" color={colors.accent} />
                                    <Text style={styles.centerText}>正在读取联系人…</Text>
                                </View>
                            ) : null}
                            {!contactLoading && !filteredContacts.length ? (
                                <Text style={styles.contactEmpty}>
                                    {contacts.length ? '没有匹配的职员' : '暂无可聊天职员'}
                                </Text>
                            ) : null}
                            {filteredContacts.map((contact) => (
                                <TouchableOpacity
                                    key={contact.username}
                                    style={styles.contactRow}
                                    onPress={() => handleSelectContact(contact)}
                                    disabled={contactStarting}
                                    activeOpacity={0.85}
                                >
                                    <View style={styles.avatar}>
                                        <Text style={styles.avatarText}>
                                            {avatarText(contact.name || contact.username)}
                                        </Text>
                                    </View>
                                    <View style={styles.contactInfo}>
                                        <Text style={styles.contactName} numberOfLines={1}>
                                            {contact.name || contact.username}
                                        </Text>
                                        <Text style={styles.contactMeta} numberOfLines={1}>
                                            {contact.username}
                                            {contact.dept ? ` · ${contact.dept}` : ''}
                                        </Text>
                                    </View>
                                    <Text style={styles.contactAction}>
                                        {contactStarting ? '…' : '聊天'}
                                    </Text>
                                </TouchableOpacity>
                            ))}
                        </ScrollView>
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
    errorText: {
        marginHorizontal: 14,
        marginTop: 8,
        fontSize: 12,
        color: colors.danger,
    },
    fixedNotice: {paddingHorizontal: 12, paddingTop: 10},
    list: {
        flex: 1,
    },
    listContent: {
        paddingHorizontal: 12,
        paddingTop: 8,
        paddingBottom: 96,
        gap: 8,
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
    conversationRow: {
        flexDirection: 'row',
        alignItems: 'center',
        gap: 11,
        borderRadius: 14,
        borderWidth: 1,
        borderColor: colors.border,
        backgroundColor: colors.card,
        paddingHorizontal: 12,
        paddingVertical: 11,
    },
    avatar: {
        width: 44,
        height: 44,
        borderRadius: 15,
        backgroundColor: colors.tint,
        alignItems: 'center',
        justifyContent: 'center',
    },
    systemAvatar: {
        backgroundColor: colors.cyanBg,
    },
    avatarText: {
        fontSize: 17,
        fontWeight: '800',
        color: colors.accent,
    },
    conversationMain: {
        flex: 1,
        minWidth: 0,
        gap: 6,
    },
    conversationTopRow: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 8,
    },
    conversationName: {
        flex: 1,
        fontSize: 14,
        fontWeight: '800',
        color: colors.text,
    },
    conversationDept: {
        fontSize: 11,
        fontWeight: '600',
        color: colors.hint,
    },
    conversationTime: {
        fontSize: 10.5,
        color: colors.hint,
        flexShrink: 0,
    },
    conversationBottomRow: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 8,
    },
    conversationPreview: {
        flex: 1,
        fontSize: 12,
        color: colors.muted,
    },
    unreadBadge: {
        minWidth: 18,
        height: 18,
        borderRadius: 9,
        paddingHorizontal: 5,
        backgroundColor: '#ef4444',
        alignItems: 'center',
        justifyContent: 'center',
    },
    unreadBadgeText: {
        fontSize: 10,
        fontWeight: '800',
        color: '#ffffff',
    },
    fab: {
        position: 'absolute',
        right: 18,
        bottom: 22,
        width: 54,
        height: 54,
        borderRadius: 27,
        backgroundColor: colors.primary,
        alignItems: 'center',
        justifyContent: 'center',
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 6},
        shadowOpacity: 0.35,
        shadowRadius: 10,
        elevation: 7,
    },
    fabText: {
        marginTop: -2,
        fontSize: 28,
        lineHeight: 30,
        fontWeight: '600',
        color: colors.onPrimary,
    },
    modalMask: {
        flex: 1,
        backgroundColor: 'rgba(15, 23, 42, 0.45)',
        justifyContent: 'flex-end',
    },
    modalSheet: {
        maxHeight: '72%',
        borderTopLeftRadius: 20,
        borderTopRightRadius: 20,
        backgroundColor: colors.card,
        paddingTop: 14,
        paddingBottom: 18,
    },
    modalHeader: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        paddingHorizontal: 16,
        paddingBottom: 10,
    },
    modalTitle: {
        fontSize: 16,
        fontWeight: '800',
        color: colors.text,
    },
    modalClose: {
        fontSize: 13,
        fontWeight: '600',
        color: colors.muted,
    },
    searchInput: {
        marginHorizontal: 16,
        marginBottom: 8,
        height: 38,
        borderRadius: 12,
        borderWidth: 1,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        paddingHorizontal: 12,
        fontSize: 13,
        color: colors.text,
    },
    contactScroll: {
        flexGrow: 0,
    },
    contactList: {
        paddingHorizontal: 16,
        paddingBottom: 8,
        gap: 4,
    },
    contactRow: {
        flexDirection: 'row',
        alignItems: 'center',
        gap: 10,
        paddingVertical: 9,
        paddingHorizontal: 4,
        borderRadius: 12,
    },
    contactInfo: {
        flex: 1,
        minWidth: 0,
        gap: 3,
    },
    contactName: {
        fontSize: 14,
        fontWeight: '700',
        color: colors.text,
    },
    contactMeta: {
        fontSize: 11.5,
        color: colors.muted,
    },
    contactAction: {
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.accent,
    },
    contactEmpty: {
        paddingVertical: 22,
        fontSize: 12.5,
        color: colors.hint,
        textAlign: 'center',
    },
});
