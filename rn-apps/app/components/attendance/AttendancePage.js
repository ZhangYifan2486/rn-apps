/**
 * 考勤页
 * 对接 java-custom 员工管理接口（/api/employee）：
 *  - 考勤 / 加班 / 出差 / 请假 记录分页查询
 *  - 支持补卡、加班、出差、请假申请（职员提交自动归属本人）
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import FormDrawer from '../common/FormDrawer';
import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {
    ActivityIndicator,
    Alert,
    PermissionsAndroid,
    Platform,
    RefreshControl,
    ScrollView,
    StyleSheet,
    Text,
    TextInput,
    TouchableOpacity,
    View,
} from 'react-native';
import Geolocation from '@react-native-community/geolocation';
import DateTimeField from '../common/DateTimeField';
import {employeeApi} from '../../api';


const TYPE_TABS = ['checkin', 'overtime', 'trip', 'leave'];

const APPLY_TYPES = [
    {key: 'attendance', label: '补卡', icon: '⏱️'},
    {key: 'overtime', label: '加班', icon: '🌙'},
    {key: 'trip', label: '出差', icon: '✈️'},
    {key: 'leave', label: '请假', icon: '🏖️'},
];

const LEAVE_TYPES = ['事假', '病假', '年假', '调休', '婚假', '产假', '其他'];

const TIME_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

const pad = n => (n < 10 ? `0${n}` : `${n}`);

const formatDate = date =>
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;

const todayStr = () => formatDate(new Date());

const LOCATION_ERROR_TEXT = {
    1: '未授予定位权限',
    2: '当前位置不可用，请检查定位服务是否开启',
    3: '获取位置超时',
};

// Android 端由 PermissionsAndroid 统一申请定位权限，避免定位库重复弹窗
if (Platform.OS === 'android') {
    Geolocation.setRNConfiguration({skipPermissionRequests: true});
}

const requestLocationPermission = async () => {
    if (Platform.OS !== 'android') {
        return true;
    }
    const fine = PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION;
    const coarse = PermissionsAndroid.PERMISSIONS.ACCESS_COARSE_LOCATION;
    if (
        (await PermissionsAndroid.check(fine)) ||
        (await PermissionsAndroid.check(coarse))
    ) {
        return true;
    }
    const result = await PermissionsAndroid.requestMultiple([fine, coarse]);
    return (
        result[fine] === PermissionsAndroid.RESULTS.GRANTED ||
        result[coarse] === PermissionsAndroid.RESULTS.GRANTED
    );
};

const getCurrentLocation = async () => {
    const granted = await requestLocationPermission();
    if (!granted) {
        throw new Error('未授予定位权限');
    }
    return new Promise((resolve, reject) => {
        Geolocation.getCurrentPosition(
            position => {
                const coords = position?.coords;
                if (
                    !coords ||
                    !Number.isFinite(coords.longitude) ||
                    !Number.isFinite(coords.latitude)
                ) {
                    reject(new Error('无法获取当前位置'));
                    return;
                }
                resolve({
                    longitude: coords.longitude,
                    latitude: coords.latitude,
                });
            },
            error => {
                reject(
                    new Error(
                        LOCATION_ERROR_TEXT[error?.code] ||
                            error?.message ||
                            '无法获取当前位置',
                    ),
                );
            },
            {enableHighAccuracy: true, timeout: 10000, maximumAge: 0},
        );
    });
};

const formatDateTime = value => {
    if (!value) {
        return '—';
    }
    return String(value).replace('T', ' ').slice(0, 16);
};

const formatTime = value => {
    if (!value) {
        return '—';
    }
    const text = String(value);
    const timePart = text.includes('T') ? text.split('T')[1] : text;
    return timePart ? timePart.slice(0, 5) : '—';
};

const formatHours = value => {
    const num = Number(value);
    if (!Number.isFinite(num)) {
        return '0';
    }
    return String(Math.round(num * 100) / 100);
};

const tripDays = (start, end) => {
    if (!start || !end) {
        return 1;
    }
    const startTime = new Date(`${start}T00:00:00`).getTime();
    const endTime = new Date(`${end}T00:00:00`).getTime();
    if (!Number.isFinite(startTime) || !Number.isFinite(endTime) || endTime < startTime) {
        return 1;
    }
    return Math.round((endTime - startTime) / 86400000) + 1;
};

const createEmptyForm = () => ({
    type: 'attendance',
    date: todayStr(),
    endDate: todayStr(),
    destination: '',
    leaveType: '事假',
    startClock: '18:00',
    endClock: '20:00',
    checkInTime: '08:00',
    checkOutTime: '17:00',
    reason: '',
});

const pickRecords = result => {
    if (result.status !== 'fulfilled') {
        return [];
    }
    const page = result.value;
    return Array.isArray(page?.records) ? page.records : [];
};

export default function AttendancePage() {
    const {styles, colors} = useThemeStyles(createStyles);
    const TYPE_CONFIG = {
        checkin: {label: '考勤', icon: '⏱️', unit: '小时', color: colors.accent, bg: colors.tint},
        overtime: {label: '加班', icon: '🌙', unit: '小时', color: colors.warning, bg: colors.warningBg},
        trip: {label: '出差', icon: '✈️', unit: '天', color: colors.cyan, bg: colors.cyanBg},
        leave: {label: '请假', icon: '🏖️', unit: '天', color: colors.purple, bg: colors.purpleBg},
    };
    const STATUS_CONFIG = {
        PENDING: {label: '待审批', color: colors.warning, bg: colors.warningBg},
        APPROVED: {label: '已通过', color: colors.success, bg: colors.successBg},
        REJECTED: {label: '已驳回', color: colors.danger, bg: colors.dangerBg},
    };
    const [records, setRecords] = useState({
        checkin: [],
        overtime: [],
        trip: [],
        leave: [],
    });
    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');
    const [tab, setTab] = useState('checkin');
    const [punching, setPunching] = useState(false);

    const [modalVisible, setModalVisible] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [formError, setFormError] = useState('');
    const [form, setForm] = useState(createEmptyForm);

    const fetchAll = useCallback(async (isRefresh = false) => {
        if (isRefresh) {
            setRefreshing(true);
        } else {
            setLoading(true);
        }
        setError('');

        const params = {current: 1, size: 100};
        const [attendanceRes, overtimeRes, tripRes, leaveRes] = await Promise.allSettled([
            employeeApi.attendancePage(params),
            employeeApi.overtimePage(params),
            employeeApi.tripPage(params),
            employeeApi.leavePage(params),
        ]);

        const failed = [];
        if (attendanceRes.status !== 'fulfilled') {
            failed.push('考勤');
        }
        if (overtimeRes.status !== 'fulfilled') {
            failed.push('加班');
        }
        if (tripRes.status !== 'fulfilled') {
            failed.push('出差');
        }
        if (leaveRes.status !== 'fulfilled') {
            failed.push('请假');
        }

        setRecords({
            checkin: pickRecords(attendanceRes),
            overtime: pickRecords(overtimeRes),
            trip: pickRecords(tripRes),
            leave: pickRecords(leaveRes),
        });

        if (failed.length) {
            const detail = [
                attendanceRes,
                overtimeRes,
                tripRes,
                leaveRes,
            ]
                .filter(item => item.status === 'rejected')
                .map(item => item.reason?.message)
                .filter(Boolean)[0];
            setError(
                `${failed.join('、')}记录加载失败${detail ? `：${detail}` : '，请稍后下拉刷新重试'}`,
            );
        }

        if (isRefresh) {
            setRefreshing(false);
        } else {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        fetchAll();
    }, [fetchAll]);

    const stats = useMemo(() => {
        const overtimeHours = records.overtime.reduce(
            (total, item) => total + (Number(item.hours) || 0),
            0,
        );
        return {
            checkin: records.checkin.length,
            overtimeHours: Math.round(overtimeHours * 100) / 100,
            tripCount: records.trip.length,
            leaveCount: records.leave.length,
        };
    }, [records]);

    const submitPunch = async payload => {
        try {
            const record = await employeeApi.punchAttendance(payload);
            setNotice(record?.checkOut ? '下班打卡成功' : '上班打卡成功');
            await fetchAll(true);
        } catch (e) {
            setError(e?.message || '打卡失败，请稍后重试');
        }
    };

    const handlePunch = async () => {
        if (punching) {
            return;
        }
        setPunching(true);
        setError('');
        setNotice('');
        let location;
        try {
            location = await getCurrentLocation();
        } catch (e) {
            setPunching(false);
            Alert.alert(
                '无法获取当前位置',
                `${e?.message || '定位失败'}，是否仍要打卡？`,
                [
                    {
                        text: '取消',
                        style: 'cancel',
                        onPress: () => setNotice('已取消打卡'),
                    },
                    {
                        text: '仍要打卡',
                        onPress: async () => {
                            setPunching(true);
                            try {
                                await submitPunch({});
                            } finally {
                                setPunching(false);
                            }
                        },
                    },
                ],
                {cancelable: true},
            );
            return;
        }
        try {
            await submitPunch({
                longitude: location.longitude,
                latitude: location.latitude,
            });
        } finally {
            setPunching(false);
        }
    };

    const openApplyModal = () => {
        setForm(createEmptyForm());
        setFormError('');
        setNotice('');
        setModalVisible(true);
    };

    const closeApplyModal = () => {
        if (!submitting) {
            setModalVisible(false);
        }
    };

    const handleSubmit = async () => {
        setFormError('');
        const type = form.type;
        const date = String(form.date || '').trim();
        const endDate = String(form.endDate || '').trim();
        const reason = String(form.reason || '').trim();

        if (!DATE_RE.test(date)) {
            setFormError('日期格式应为 YYYY-MM-DD');
            return;
        }

        setSubmitting(true);
        try {
            let successText = '';
            let nextTab = 'checkin';

            if (type === 'attendance') {
                const checkIn = String(form.checkInTime || '').trim();
                const checkOut = String(form.checkOutTime || '').trim();
                if (checkIn && !TIME_RE.test(checkIn)) {
                    setFormError('上班打卡时间格式应为 HH:mm');
                    return;
                }
                if (checkOut && !TIME_RE.test(checkOut)) {
                    setFormError('下班打卡时间格式应为 HH:mm');
                    return;
                }
                if (checkIn && checkOut && checkOut < checkIn) {
                    setFormError('下班打卡时间不能早于上班打卡时间');
                    return;
                }
                const payload = {workDate: date};
                if (checkIn) {
                    payload.checkIn = `${date}T${checkIn}:00`;
                }
                if (checkOut) {
                    payload.checkOut = `${date}T${checkOut}:00`;
                }
                if (reason) {
                    payload.remark = reason;
                }
                await employeeApi.createAttendance(payload);
                successText = '补卡申请已提交，等待审批';
                nextTab = 'checkin';
            } else if (type === 'overtime') {
                const startClock = String(form.startClock || '').trim();
                const endClock = String(form.endClock || '').trim();
                if (!TIME_RE.test(startClock) || !TIME_RE.test(endClock)) {
                    setFormError('加班起止时间格式应为 HH:mm');
                    return;
                }
                if (endClock <= startClock) {
                    setFormError('加班结束时间必须晚于开始时间');
                    return;
                }
                const payload = {
                    workDate: date,
                    startTime: `${date}T${startClock}:00`,
                    endTime: `${date}T${endClock}:00`,
                };
                if (reason) {
                    payload.reason = reason;
                }
                await employeeApi.createOvertime(payload);
                successText = '加班记录已创建';
                nextTab = 'overtime';
            } else if (type === 'trip') {
                const destination = String(form.destination || '').trim();
                if (!destination) {
                    setFormError('请填写出差目的地');
                    return;
                }
                if (!DATE_RE.test(endDate)) {
                    setFormError('结束日期格式应为 YYYY-MM-DD');
                    return;
                }
                if (endDate < date) {
                    setFormError('出差结束日期不能早于开始日期');
                    return;
                }
                const payload = {
                    destination,
                    startDate: date,
                    endDate,
                };
                if (reason) {
                    payload.reason = reason;
                }
                await employeeApi.createTrip(payload);
                successText = '出差记录已创建';
                nextTab = 'trip';
            } else {
                const startClock = String(form.startClock || '').trim();
                const endClock = String(form.endClock || '').trim();
                if (!TIME_RE.test(startClock) || !TIME_RE.test(endClock)) {
                    setFormError('请假起止时间格式应为 HH:mm');
                    return;
                }
                if (!DATE_RE.test(endDate)) {
                    setFormError('结束日期格式应为 YYYY-MM-DD');
                    return;
                }
                if (`${endDate}T${endClock}` <= `${date}T${startClock}`) {
                    setFormError('请假结束时间必须晚于开始时间');
                    return;
                }
                const payload = {
                    leaveType: form.leaveType,
                    startTime: `${date}T${startClock}:00`,
                    endTime: `${endDate}T${endClock}:00`,
                };
                if (reason) {
                    payload.reason = reason;
                }
                await employeeApi.createLeave(payload);
                successText = '请假申请已提交，等待审批';
                nextTab = 'leave';
            }

            setModalVisible(false);
            setTab(nextTab);
            setNotice(successText);
            fetchAll(true);
        } catch (e) {
            setFormError(e?.message || '提交失败，请稍后重试');
        } finally {
            setSubmitting(false);
        }
    };

    const renderVisualRecord = (item, type) => {
        const cfg = TYPE_CONFIG[type];
        const status = STATUS_CONFIG[item.status];
        let title = '';
        let meta = '';
        let desc = '';
        let side = null;
        let badge = null;

        if (type === 'checkin') {
            title = item.remark || '考勤记录';
            meta = `${item.workDate || '—'} · 上班 ${formatTime(item.checkIn)} ~ 下班 ${formatTime(item.checkOut)}`;
        } else if (type === 'overtime') {
            title = item.reason || '加班';
            meta = `${item.workDate || '—'} · ${formatTime(item.startTime)} ~ ${formatTime(item.endTime)}`;
            side = (
                <Text style={[styles.sideValue, {color: cfg.color}]}>
                    {formatHours(item.hours)} 小时
                </Text>
            );
        } else if (type === 'trip') {
            title = item.destination || '出差';
            desc = item.reason || '';
            meta = `${item.startDate || '—'} ~ ${item.endDate || '—'}`;
            side = (
                <Text style={[styles.sideValue, {color: cfg.color}]}>
                    {tripDays(item.startDate, item.endDate)} 天
                </Text>
            );
        } else if (type === 'leave') {
            title = item.reason || '请假';
            meta = `${item.leaveType || '请假'} · ${formatDateTime(item.startTime)} ~ ${formatDateTime(item.endTime)}`;
        }

        if (status) {
            badge = (
                <View style={[styles.badge, {backgroundColor: status.bg}]}>
                    <Text style={[styles.badgeText, {color: status.color}]}>{status.label}</Text>
                </View>
            );
        }

        return (
            <View key={`${type}-${item.id}`} style={styles.recordCard}>
                <View style={[styles.recordIconBox, {backgroundColor: cfg.bg}]}>
                    <Text style={styles.recordIcon}>{cfg.icon}</Text>
                </View>
                <View style={styles.recordBody}>
                    <View style={styles.recordHeader}>
                        <Text style={styles.recordTitle} numberOfLines={1}>
                            {title}
                        </Text>
                        {badge || side}
                    </View>
                    <Text style={styles.recordMeta} numberOfLines={2}>
                        {meta}
                    </Text>
                    {desc ? (
                        <Text style={styles.recordDesc} numberOfLines={2}>
                            {desc}
                        </Text>
                    ) : null}
                </View>
            </View>
        );
    };

    const visibleRecords = records[tab] || [];

    return (
        <View style={styles.container}>
            <View style={styles.fixedHeader}>
                {/* 考勤概览 */}
                <View style={styles.overviewCard}>
                    <Text style={styles.overviewTitle}>我的记录概览</Text>
                    <View style={styles.overviewRow}>
                        <View style={styles.overviewItem}>
                            <Text style={styles.overviewValue}>{stats.checkin}</Text>
                            <Text style={styles.overviewLabel}>考勤（条）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={styles.overviewValue}>
                                {stats.overtimeHours}
                            </Text>
                            <Text style={styles.overviewLabel}>加班（小时）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={styles.overviewValue}>
                                {stats.tripCount}
                            </Text>
                            <Text style={styles.overviewLabel}>出差（次）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={styles.overviewValue}>
                                {stats.leaveCount}
                            </Text>
                            <Text style={styles.overviewLabel}>请假（次）</Text>
                        </View>
                    </View>
                </View>

                {/* 记录类型切换 */}
                <View style={styles.typeTabs}>
                    {TYPE_TABS.map(type => {
                        const cfg = TYPE_CONFIG[type];
                        const active = tab === type;
                        return (
                            <TouchableOpacity
                                key={type}
                                style={[styles.typeTab, active && styles.typeTabActive]}
                                onPress={() => setTab(type)}
                                activeOpacity={0.8}
                            >
                                <Text style={styles.typeTabIcon}>{cfg.icon}</Text>
                                <Text style={[styles.typeTabText, active && styles.typeTabTextActive]}>
                                    {cfg.label}
                                </Text>
                            </TouchableOpacity>
                        );
                    })}
                </View>

                {notice ? (
                    <View style={styles.noticeBox}>
                        <Text style={styles.noticeText}>{notice}</Text>
                    </View>
                ) : null}
                {error ? (
                    <View style={styles.errorBox}>
                        <Text style={styles.errorText}>{error}</Text>
                    </View>
                ) : null}

                <TouchableOpacity
                    style={styles.applyButton}
                    onPress={openApplyModal}
                    activeOpacity={0.85}
                >
                    <Text style={styles.applyButtonText}>＋ 发起申请</Text>
                </TouchableOpacity>

            </View>
            <ScrollView
                key={tab}
                style={styles.scroll}
                contentContainerStyle={styles.content}
                showsVerticalScrollIndicator={false}
                refreshControl={
                    <RefreshControl
                        refreshing={refreshing}
                        onRefresh={() => fetchAll(true)}
                        title="正在刷新"
                    />
                }
            >
                {loading ? (
                    <View style={styles.loadingBox}>
                        <ActivityIndicator color={colors.accent} />
                        <Text style={styles.loadingText}>正在加载考勤数据…</Text>
                    </View>
                ) : visibleRecords.length === 0 ? (
                    <View style={styles.emptyBox}>
                        <Text style={styles.emptyIcon}>{TYPE_CONFIG[tab].icon}</Text>
                        <Text style={styles.emptyTitle}>暂无{TYPE_CONFIG[tab].label}记录</Text>
                        <Text style={styles.emptyDesc}>
                            {tab === 'checkin'
                                ? '点击「发起申请」提交补卡，记录会显示在这里'
                                : `点击「发起申请」提交${TYPE_CONFIG[tab].label}记录`}
                        </Text>
                    </View>
                ) : (
                    visibleRecords.map(item => renderVisualRecord(item, tab))
                )}

                <Text style={styles.footerTip}>数据来自 java-custom 员工管理接口 · 下拉刷新</Text>
            </ScrollView>

            {/* 右下角浮动打卡按钮 */}
            <TouchableOpacity
                style={[styles.punchButton, punching && styles.punchButtonDisabled]}
                onPress={handlePunch}
                disabled={punching}
                activeOpacity={0.85}
                accessibilityLabel="打卡"
            >
                {punching ? (
                    <ActivityIndicator size="small" color={colors.onPrimary} />
                ) : (
                    <Text style={styles.punchButtonText}>打卡</Text>
                )}
            </TouchableOpacity>

            {/* 考勤申请抽屉 */}
            <FormDrawer
                visible={modalVisible}
                title="发起申请"
                subtitle="选择申请类型并填写信息"
                error={formError}
                submitting={submitting}
                onClose={closeApplyModal}
                onSubmit={handleSubmit}
                submitLabel="提交申请"
            >
                <Text style={styles.fieldLabel}>申请类型</Text>
                <View style={styles.applyTypeRow}>
                    {APPLY_TYPES.map(item => {
                        const active = form.type === item.key;
                        return (
                            <TouchableOpacity
                                key={item.key}
                                style={[
                                    styles.applyTypeChip,
                                    active && styles.applyTypeChipActive,
                                ]}
                                onPress={() =>
                                    setForm(prev => ({...prev, type: item.key}))
                                }
                                activeOpacity={0.8}
                            >
                                <Text
                                    style={[
                                        styles.applyTypeChipText,
                                        active && styles.applyTypeChipTextActive,
                                    ]}
                                >
                                    {item.icon} {item.label}
                                </Text>
                            </TouchableOpacity>
                        );
                    })}
                </View>

                {form.type === 'attendance' ? (
                    <>
                        <Text style={styles.fieldLabel}>补卡日期</Text>
                        <DateTimeField
                            label="补卡日期"
                            value={form.date}
                            disabled={submitting}
                            onChange={value => setForm(prev => ({
                                ...prev, date: value,
                                endDate: prev.endDate < value ? value : prev.endDate,
                            }))}
                        />
                        <View style={styles.clockRow}>
                            <View style={styles.clockCol}>
                                <Text style={styles.fieldLabel}>上班打卡</Text>
                                <DateTimeField
                                    label="上班打卡"
                                    value={form.checkInTime}
                                    disabled={submitting}
                                    mode="time"
                                    clearable
                                    onChange={value => setForm(prev => ({...prev, checkInTime: value}))}
                                />
                            </View>
                            <View style={styles.clockColLast}>
                                <Text style={styles.fieldLabel}>下班打卡</Text>
                                <DateTimeField
                                    label="下班打卡"
                                    value={form.checkOutTime}
                                    disabled={submitting}
                                    mode="time"
                                    clearable
                                    onChange={value => setForm(prev => ({...prev, checkOutTime: value}))}
                                />
                            </View>
                        </View>
                        <Text style={styles.fieldLabel}>补卡说明</Text>
                        <TextInput
                            style={[styles.input, styles.inputMultiline]}
                            value={form.reason}
                            onChangeText={value =>
                                setForm(prev => ({...prev, reason: value}))
                            }
                            placeholder="请填写补卡说明（可选）"
                            placeholderTextColor={colors.hint}
                            multiline
                        />
                    </>
                ) : null}

                {form.type === 'overtime' ? (
                    <>
                        <Text style={styles.fieldLabel}>加班日期</Text>
                        <DateTimeField
                            label="加班日期"
                            value={form.date}
                            disabled={submitting}
                            onChange={value => setForm(prev => ({
                                ...prev, date: value,
                                endDate: prev.endDate < value ? value : prev.endDate,
                            }))}
                        />
                        <View style={styles.clockRow}>
                            <View style={styles.clockCol}>
                                <Text style={styles.fieldLabel}>开始时间</Text>
                                <DateTimeField
                                    label="开始时间"
                                    value={form.startClock}
                                    disabled={submitting}
                                    mode="time"
                                    onChange={value => setForm(prev => ({...prev, startClock: value}))}
                                />
                            </View>
                            <View style={styles.clockColLast}>
                                <Text style={styles.fieldLabel}>结束时间</Text>
                                <DateTimeField
                                    label="结束时间"
                                    value={form.endClock}
                                    disabled={submitting}
                                    mode="time"
                                    onChange={value => setForm(prev => ({...prev, endClock: value}))}
                                />
                            </View>
                        </View>
                        <Text style={styles.fieldLabel}>加班事由</Text>
                        <TextInput
                            style={[styles.input, styles.inputMultiline]}
                            value={form.reason}
                            onChangeText={value =>
                                setForm(prev => ({...prev, reason: value}))
                            }
                            placeholder="请填写加班事由（可选）"
                            placeholderTextColor={colors.hint}
                            multiline
                        />
                    </>
                ) : null}

                {form.type === 'trip' ? (
                    <>
                        <Text style={styles.fieldLabel}>出差目的地</Text>
                        <TextInput
                            style={styles.input}
                            value={form.destination}
                            onChangeText={value =>
                                setForm(prev => ({...prev, destination: value}))
                            }
                            placeholder="请输入目的地"
                            placeholderTextColor={colors.hint}
                        />
                        <View style={styles.clockRow}>
                            <View style={styles.clockCol}>
                                <Text style={styles.fieldLabel}>开始日期</Text>
                                <DateTimeField
                                    label="开始日期"
                                    value={form.date}
                                    disabled={submitting}
                                    onChange={value => setForm(prev => ({
                                        ...prev, date: value,
                                        endDate: prev.endDate < value ? value : prev.endDate,
                                    }))}
                                />
                            </View>
                            <View style={styles.clockColLast}>
                                <Text style={styles.fieldLabel}>结束日期</Text>
                                <DateTimeField
                                    label="结束日期"
                                    value={form.endDate}
                                    disabled={submitting}
                                    minimumDate={form.date}
                                    onChange={value => setForm(prev => ({...prev, endDate: value}))}
                                />
                            </View>
                        </View>
                        <Text style={styles.fieldLabel}>出差事由</Text>
                        <TextInput
                            style={[styles.input, styles.inputMultiline]}
                            value={form.reason}
                            onChangeText={value =>
                                setForm(prev => ({...prev, reason: value}))
                            }
                            placeholder="请填写出差事由（可选）"
                            placeholderTextColor={colors.hint}
                            multiline
                        />
                    </>
                ) : null}

                {form.type === 'leave' ? (
                    <>
                        <Text style={styles.fieldLabel}>请假类型</Text>
                        <View style={styles.leaveTypeRow}>
                            {LEAVE_TYPES.map(item => {
                                const active = form.leaveType === item;
                                return (
                                    <TouchableOpacity
                                        key={item}
                                        style={[
                                            styles.leaveTypeChip,
                                            active && styles.leaveTypeChipActive,
                                        ]}
                                        onPress={() =>
                                            setForm(prev => ({...prev, leaveType: item}))
                                        }
                                        activeOpacity={0.8}
                                    >
                                        <Text
                                            style={[
                                                styles.leaveTypeChipText,
                                                active && styles.leaveTypeChipTextActive,
                                            ]}
                                        >
                                            {item}
                                        </Text>
                                    </TouchableOpacity>
                                );
                            })}
                        </View>
                        <View style={styles.clockRow}>
                            <View style={styles.clockCol}>
                                <Text style={styles.fieldLabel}>开始日期</Text>
                                <DateTimeField
                                    label="开始日期"
                                    value={form.date}
                                    disabled={submitting}
                                    onChange={value => setForm(prev => ({
                                        ...prev, date: value,
                                        endDate: prev.endDate < value ? value : prev.endDate,
                                    }))}
                                />
                            </View>
                            <View style={styles.clockColLast}>
                                <Text style={styles.fieldLabel}>开始时间</Text>
                                <DateTimeField
                                    label="开始时间"
                                    value={form.startClock}
                                    disabled={submitting}
                                    mode="time"
                                    onChange={value => setForm(prev => ({...prev, startClock: value}))}
                                />
                            </View>
                        </View>
                        <View style={styles.clockRow}>
                            <View style={styles.clockCol}>
                                <Text style={styles.fieldLabel}>结束日期</Text>
                                <DateTimeField
                                    label="结束日期"
                                    value={form.endDate}
                                    disabled={submitting}
                                    minimumDate={form.date}
                                    onChange={value => setForm(prev => ({...prev, endDate: value}))}
                                />
                            </View>
                            <View style={styles.clockColLast}>
                                <Text style={styles.fieldLabel}>结束时间</Text>
                                <DateTimeField
                                    label="结束时间"
                                    value={form.endClock}
                                    disabled={submitting}
                                    mode="time"
                                    onChange={value => setForm(prev => ({...prev, endClock: value}))}
                                />
                            </View>
                        </View>
                        <Text style={styles.fieldLabel}>请假事由</Text>
                        <TextInput
                            style={[styles.input, styles.inputMultiline]}
                            value={form.reason}
                            onChangeText={value =>
                                setForm(prev => ({...prev, reason: value}))
                            }
                            placeholder="请填写请假事由（可选）"
                            placeholderTextColor={colors.hint}
                            multiline
                        />
                    </>
                ) : null}
            </FormDrawer>
        </View>
    );
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: colors.background,
    },
    scroll: {
        flex: 1,
    },
    fixedHeader: {
        paddingHorizontal: 12,
        paddingTop: 10,
    },
    content: {
        paddingHorizontal: 12,
        paddingBottom: 96,
    },
    punchButton: {
        position: 'absolute',
        right: 18,
        bottom: 22,
        width: 58,
        height: 58,
        borderRadius: 29,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 6},
        shadowOpacity: 0.35,
        shadowRadius: 10,
        elevation: 6,
        zIndex: 10,
    },
    punchButtonDisabled: {
        opacity: 0.7,
    },
    punchButtonText: {
        fontSize: 14,
        fontWeight: '800',
        color: colors.onPrimary,
    },
    overviewCard: {
        backgroundColor: colors.banner,
        borderRadius: 14,
        padding: 12,
        marginBottom: 10,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 5},
        shadowOpacity: 0.22,
        shadowRadius: 10,
        elevation: 3,
    },
    overviewTitle: {
        fontSize: 11.5,
        fontWeight: '600',
        color: colors.bannerMuted,
        letterSpacing: 1,
    },
    overviewRow: {
        flexDirection: 'row',
        marginTop: 8,
    },
    overviewItem: {
        flex: 1,
        alignItems: 'center',
    },
    overviewValue: {
        fontSize: 17,
        fontWeight: '800',
        color: colors.bannerText,
    },
    overviewLabel: {
        marginTop: 2,
        fontSize: 10,
        color: colors.bannerMuted,
    },
    typeTabs: {
        flexDirection: 'row',
        backgroundColor: colors.subtle,
        borderRadius: 10,
        padding: 3,
        marginBottom: 10,
    },
    typeTab: {
        flex: 1,
        height: 32,
        borderRadius: 8,
        flexDirection: 'row',
        justifyContent: 'center',
        alignItems: 'center',
    },
    typeTabActive: {
        backgroundColor: colors.card,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 2},
        shadowOpacity: 0.08,
        shadowRadius: 6,
        elevation: 2,
    },
    typeTabIcon: {
        fontSize: 12,
        marginRight: 2,
    },
    typeTabText: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.muted,
    },
    typeTabTextActive: {
        color: colors.accent,
    },
    noticeBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: colors.successBg,
        borderWidth: 1,
        borderColor: colors.successBorder,
    },
    noticeText: {
        fontSize: 12,
        color: colors.success,
    },
    errorBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: colors.dangerBg,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
    },
    errorText: {
        fontSize: 12,
        color: colors.danger,
    },
    applyButton: {
        height: 36,
        borderRadius: 10,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        marginBottom: 10,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 4},
        shadowOpacity: 0.22,
        shadowRadius: 8,
        elevation: 3,
    },
    applyButtonText: {
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.onPrimary,
    },
    loadingBox: {
        paddingVertical: 30,
        alignItems: 'center',
        backgroundColor: colors.card,
        borderRadius: 12,
        borderWidth: 1,
        borderColor: colors.border,
    },
    loadingText: {
        marginTop: 8,
        fontSize: 12,
        color: colors.muted,
    },
    recordCard: {
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: colors.card,
        borderRadius: 12,
        padding: 9,
        marginBottom: 7,
        borderWidth: 1,
        borderColor: colors.border,
    },
    recordIconBox: {
        width: 34,
        height: 34,
        borderRadius: 9,
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 9,
    },
    recordIcon: {
        fontSize: 15,
    },
    recordBody: {
        flex: 1,
    },
    recordHeader: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
    },
    recordTitle: {
        flex: 1,
        marginRight: 8,
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.text,
    },
    badge: {
        paddingHorizontal: 7,
        paddingVertical: 2,
        borderRadius: 999,
    },
    badgeText: {
        fontSize: 10,
        fontWeight: '700',
    },
    sideValue: {
        fontSize: 12.5,
        fontWeight: '800',
    },
    recordMeta: {
        marginTop: 3,
        fontSize: 11.5,
        color: colors.muted,
        lineHeight: 15,
    },
    recordDesc: {
        marginTop: 2,
        fontSize: 11.5,
        color: colors.secondary,
    },
    emptyBox: {
        paddingVertical: 28,
        paddingHorizontal: 16,
        borderRadius: 12,
        backgroundColor: colors.card,
        borderWidth: 1,
        borderColor: colors.border,
        alignItems: 'center',
    },
    emptyIcon: {
        fontSize: 26,
    },
    emptyTitle: {
        marginTop: 8,
        fontSize: 14,
        fontWeight: '700',
        color: colors.body,
    },
    emptyDesc: {
        marginTop: 4,
        fontSize: 12,
        color: colors.hint,
        textAlign: 'center',
        lineHeight: 17,
    },
    footerTip: {
        marginTop: 6,
        fontSize: 11,
        color: colors.hint,
        textAlign: 'center',
    },
    fieldLabel: {
        marginTop: 14,
        marginBottom: 6,
        fontSize: 12.5,
        fontWeight: '600',
        color: colors.body,
    },
    applyTypeRow: {
        flexDirection: 'row',
    },
    applyTypeChip: {
        flex: 1,
        height: 38,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 6,
    },
    applyTypeChipActive: {
        borderColor: colors.accent,
        backgroundColor: colors.tint,
    },
    applyTypeChipText: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.secondary,
    },
    applyTypeChipTextActive: {
        color: colors.accent,
    },
    clockRow: {
        flexDirection: 'row',
    },
    clockCol: {
        flex: 1,
        marginRight: 10,
    },
    clockColLast: {
        flex: 1,
    },
    leaveTypeRow: {
        flexDirection: 'row',
        flexWrap: 'wrap',
    },
    leaveTypeChip: {
        paddingHorizontal: 10,
        height: 32,
        borderRadius: 9,
        borderWidth: 1.2,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 8,
        marginBottom: 8,
    },
    leaveTypeChipActive: {
        borderColor: colors.purple,
        backgroundColor: colors.purpleBg,
    },
    leaveTypeChipText: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.secondary,
    },
    leaveTypeChipTextActive: {
        color: colors.purple,
    },
    input: {
        height: 44,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        paddingHorizontal: 12,
        fontSize: 14,
        color: colors.text,
    },
    inputMultiline: {
        height: 72,
        paddingTop: 10,
        textAlignVertical: 'top',
    },
});
