import React, {useMemo, useState} from 'react';
import {
    ActivityIndicator, Animated, KeyboardAvoidingView, Modal, PanResponder, Platform,
    Pressable, ScrollView, StyleSheet, Text, TouchableOpacity, View,
} from 'react-native';
import {useSafeAreaInsets} from 'react-native-safe-area-context';

export default function FormDrawer({
    visible, title, subtitle, children, error, submitting, submitDisabled,
    onClose, onSubmit, submitLabel,
}) {
    const insets = useSafeAreaInsets();
    const [offset] = useState(() => new Animated.Value(0));
    const disabled = submitting || submitDisabled;
    // 只有标题区处理下拉，表单内容保留原生滚动手势。
    const drag = useMemo(() => {
        const restore = () => Animated.spring(offset, {
            toValue: 0, useNativeDriver: true, overshootClamping: true,
        }).start();
        return PanResponder.create({
            onStartShouldSetPanResponder: () => !submitting,
            onPanResponderGrant: () => offset.stopAnimation(),
            onPanResponderMove: (_, {dy}) => offset.setValue(Math.max(0, dy)),
            onPanResponderRelease: (event, {y0, dy, vy}) => {
                const distance = Math.max(dy, event.nativeEvent.pageY - y0);
                if (distance > 100 || (distance > 30 && vy > 1)) {
                    onClose();
                    offset.setValue(0);
                } else {
                    restore();
                }
            },
            onPanResponderTerminate: restore,
        });
    }, [offset, onClose, submitting]);

    return (
        <Modal
            visible={visible}
            transparent
            animationType="slide"
            onRequestClose={() => !submitting && onClose()}
        >
            <KeyboardAvoidingView
                behavior={Platform.OS === 'ios' ? 'padding' : undefined}
                style={styles.mask}
            >
                <Pressable
                    accessibilityLabel={`关闭${title}抽屉`}
                    accessibilityRole="button"
                    style={StyleSheet.absoluteFill}
                    onPress={onClose}
                    disabled={submitting}
                />
                <Animated.View style={[
                    styles.drawer,
                    {paddingBottom: Math.max(insets.bottom, 12), transform: [{translateY: offset}]},
                ]}>
                    <View {...drag.panHandlers}>
                        <View style={styles.handle} />
                        <Text style={styles.title} accessibilityRole="header">{title}</Text>
                        {!!subtitle && <Text style={styles.subtitle} numberOfLines={2}>{subtitle}</Text>}
                    </View>
                    <ScrollView
                        style={styles.body}
                        contentContainerStyle={styles.content}
                        keyboardShouldPersistTaps="handled"
                        keyboardDismissMode="on-drag"
                        showsVerticalScrollIndicator={false}
                    >
                        {children}
                    </ScrollView>
                    <View style={styles.footer}>
                        {!!error && <Text accessibilityRole="alert" style={styles.error}>{error}</Text>}
                        <View style={styles.actions}>
                            <TouchableOpacity
                                accessibilityRole="button"
                                style={[styles.button, styles.cancel]}
                                onPress={onClose}
                                disabled={submitting}
                            >
                                <Text style={styles.cancelText}>取消</Text>
                            </TouchableOpacity>
                            <TouchableOpacity
                                accessibilityRole="button"
                                style={[styles.button, styles.submit, disabled && styles.disabled]}
                                onPress={onSubmit}
                                disabled={disabled}
                            >
                                {submitting ? <ActivityIndicator color="#fff" /> :
                                    <Text style={styles.submitText}>{submitLabel}</Text>}
                            </TouchableOpacity>
                        </View>
                    </View>
                </Animated.View>
            </KeyboardAvoidingView>
        </Modal>
    );
}

const styles = StyleSheet.create({
    mask: {flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(15,23,42,0.42)'},
    drawer: {
        height: '90%', width: '100%', paddingHorizontal: 20, backgroundColor: '#fff',
        borderTopLeftRadius: 24, borderTopRightRadius: 24,
    },
    handle: {
        width: 42, height: 5, borderRadius: 3, alignSelf: 'center',
        backgroundColor: '#cbd5e1', marginVertical: 12,
    },
    title: {fontSize: 18, fontWeight: '700', color: '#0f172a'},
    subtitle: {fontSize: 13, lineHeight: 19, color: '#64748b', marginTop: 4},
    body: {flex: 1},
    content: {paddingBottom: 16},
    footer: {borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: '#dbe2ee', paddingTop: 12},
    error: {fontSize: 13, color: '#b91c1c', marginBottom: 10},
    actions: {flexDirection: 'row', gap: 10, marginBottom: 4},
    button: {flex: 1, height: 46, borderRadius: 11, justifyContent: 'center', alignItems: 'center'},
    cancel: {backgroundColor: '#f1f5f9'},
    cancelText: {fontSize: 15, fontWeight: '600', color: '#475569'},
    submit: {backgroundColor: '#4f6ef7'},
    submitText: {fontSize: 15, fontWeight: '700', color: '#fff'},
    disabled: {opacity: 0.55},
});
