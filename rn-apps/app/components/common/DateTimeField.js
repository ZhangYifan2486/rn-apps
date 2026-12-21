import {useThemeStyles} from '../../utils/ThemeContext';
import React, {useState} from 'react';
import {
    Keyboard, Modal, Platform, StyleSheet, Text, TouchableOpacity, View,
} from 'react-native';
import DateTimePicker, {DateTimePickerAndroid} from '@react-native-community/datetimepicker';
import Svg, {Circle, Path, Rect} from 'react-native-svg';

const pad = n => String(n).padStart(2, '0');

export const formatPickerValue = (date, mode) => mode === 'time'
    ? `${pad(date.getHours())}:${pad(date.getMinutes())}`
    : `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;

// 使用本地日历日期，避免 UTC 转换使选中的日期前移或后移。
function localDate(value) {
    const [year, month, day] = value.split('-').map(Number);
    return new Date(year, month - 1, day, 12);
}

function pickerValue(value, mode, minimum) {
    const now = new Date();
    if (mode === 'time') {
        if (value) {
            const [hour, minute] = value.split(':').map(Number);
            now.setHours(hour, minute, 0, 0);
        }
        return now;
    }
    const date = value ? localDate(value) : now;
    return minimum && date < minimum ? minimum : date;
}

export default function DateTimeField({
    label, value, onChange, mode = 'date', minimumDate, clearable = false, disabled = false,
}) {
    const {styles, colors, isDark} = useThemeStyles(createStyles);
    const [draft, setDraft] = useState(null);
    const isTime = mode === 'time';
    const minimum = minimumDate ? localDate(minimumDate) : undefined;
    const confirm = date => {
        setDraft(null);
        onChange(formatPickerValue(date, mode));
    };
    const open = () => {
        Keyboard.dismiss();
        const initial = pickerValue(value, mode, minimum);
        if (Platform.OS === 'android') {
            DateTimePickerAndroid.open({
                mode, value: initial, minimumDate: minimum, is24Hour: true,
                display: isTime ? 'clock' : 'calendar',
                positiveButton: {label: '确定'},
                negativeButton: {label: '取消'},
                onChange: (event, date) => {
                    if (event.type === 'set' && date) confirm(date);
                },
            });
        } else {
            setDraft(initial);
        }
    };
    return (
        <View style={styles.field}>
            <TouchableOpacity
                accessibilityRole="button"
                accessibilityLabel={`选择${label}`}
                accessibilityValue={{text: value || '未选择'}}
                disabled={disabled}
                onPress={open}
                style={styles.trigger}
            >
                <Svg width={16} height={16} viewBox="0 0 24 24" stroke={colors.accent} strokeWidth={1.8} fill="none">
                    {isTime ? (
                        <>
                            <Circle cx={12} cy={12} r={9} />
                            <Path d="M12 6v6l4 2" />
                        </>
                    ) : (
                        <>
                            <Rect x={3} y={5} width={18} height={16} rx={3} />
                            <Path d="M7 2v6m10-6v6M3 10h18" />
                        </>
                    )}
                </Svg>
                <Text adjustsFontSizeToFit numberOfLines={1} style={[styles.value, !value && styles.muted]}>
                    {value || (isTime ? '选择时间' : '选择日期')}
                </Text>
            </TouchableOpacity>
            {clearable && !!value && (
                <TouchableOpacity
                    accessibilityLabel={`清空${label}`}
                    accessibilityRole="button"
                    disabled={disabled}
                    onPress={() => onChange('')}
                    style={styles.clear}
                >
                    <Text style={styles.clearIcon}>×</Text>
                </TouchableOpacity>
            )}
            {draft && (
                <Modal transparent animationType="fade" onRequestClose={() => setDraft(null)}>
                    <View style={styles.mask}>
                        <View style={styles.sheet}>
                            <View style={styles.bar}>
                                <TouchableOpacity onPress={() => setDraft(null)}>
                                    <Text style={styles.control}>取消</Text>
                                </TouchableOpacity>
                                <Text style={styles.title}>{label}</Text>
                                <TouchableOpacity onPress={() => confirm(draft)}>
                                    <Text style={styles.control}>确定</Text>
                                </TouchableOpacity>
                            </View>
                            <DateTimePicker
                                value={draft}
                                minimumDate={minimum}
                                mode={mode}
                                display="spinner"
                                locale="zh-CN"
                                themeVariant={isDark ? 'dark' : 'light'}
                                textColor={colors.text}
                                onChange={(_, date) => date && setDraft(date)}
                            />
                        </View>
                    </View>
                </Modal>
            )}
        </View>
    );
}

const createStyles = colors => StyleSheet.create({
    field: {
        flexDirection: 'row', borderWidth: 1, borderColor: colors.outline,
        borderRadius: 10, backgroundColor: colors.field, minHeight: 44,
    },
    trigger: {flex: 1, flexDirection: 'row', alignItems: 'center', paddingLeft: 8, gap: 5},
    value: {flex: 1, color: colors.text, fontSize: 13, fontVariant: ['tabular-nums']},
    muted: {color: colors.muted},
    clear: {alignItems: 'center', justifyContent: 'center', width: 28},
    clearIcon: {fontSize: 20, color: colors.muted},
    mask: {flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(15,23,42,0.4)'},
    sheet: {backgroundColor: colors.card, borderTopLeftRadius: 18, borderTopRightRadius: 18, paddingBottom: 32},
    bar: {flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center'},
    title: {fontWeight: '600', fontSize: 16, color: colors.text},
    control: {padding: 16, color: colors.accent, fontSize: 16},
});
