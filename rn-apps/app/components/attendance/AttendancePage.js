/**
 * 考勤页
 * 对接 java-custom 员工管理接口（/api/employee）：
 *  - 考勤 / 加班 / 出差 / 请假 记录分页查询
 *  - 支持补卡、加班、出差、请假申请（职员提交自动归属本人）
 */
import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {
    ActivityIndicator,
    Alert,
    Modal,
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
import {employeeApi} from '../../api';


const TYPE_CONFIG = {
    checkin: {label: '考勤', icon: '⏱️', unit: '小时', color: '#4f6ef7', bg: '#eef2ff'},
    overtime: {label: '加班', icon: '🌙', unit: '小时', color: '#d97706', bg: '#fff7ed'},
    trip: {label: '出差', icon: '✈️', unit: '天', color: '#0891b2', bg: '#ecfeff'},
    leave: {label: '请假', icon: '🏖️', unit: '天', color: '#7c3aed', bg: '#f5f3ff'},
};

const TYPE_TABS = ['checkin', 'overtime', 'trip', 'leave'];

const APPLY_TYPES = [
    {key: 'attendance', label: '补卡', icon: '⏱️'},
    {key: 'overtime', label: '加班', icon: '🌙'},
    {key: 'trip', label: '出差', icon: '✈️'},
    {key: 'leave', label: '请假', icon: '🏖️'},
];

const LEAVE_TYPES = ['事假', '病假', '年假', '调休', '婚假', '产假', '其他'];

const STATUS_CONFIG = {
    PENDING: {label: '待审批', color: '#d97706', bg: '#fff7ed'},
    APPROVED: {label: '已通过', color: '#059669', bg: '#ecfdf5'},
    REJECTED: {label: '已驳回', color: '#dc2626', bg: '#fef2f2'},
};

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
            <ScrollView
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
                {/* 考勤概览 */}
                <View style={styles.overviewCard}>
                    <Text style={styles.overviewTitle}>我的记录概览</Text>
                    <View style={styles.overviewRow}>
                        <View style={styles.overviewItem}>
                            <Text style={styles.overviewValue}>{stats.checkin}</Text>
                            <Text style={styles.overviewLabel}>考勤（条）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={[styles.overviewValue, {color: '#fbbf24'}]}>
                                {stats.overtimeHours}
                            </Text>
                            <Text style={styles.overviewLabel}>加班（小时）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={[styles.overviewValue, {color: '#67e8f9'}]}>
                                {stats.tripCount}
                            </Text>
                            <Text style={styles.overviewLabel}>出差（次）</Text>
                        </View>
                        <View style={styles.overviewItem}>
                            <Text style={[styles.overviewValue, {color: '#e9d5ff'}]}>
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

                {loading ? (
                    <View style={styles.loadingBox}>
                        <ActivityIndicator color="#4f6ef7" />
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
                    <ActivityIndicator size="small" color="#ffffff" />
                ) : (
                    <Text style={styles.punchButtonText}>打卡</Text>
                )}
            </TouchableOpacity>

            {/* 发起申请弹窗 */}
            <Modal
                visible={modalVisible}
                transparent
                animationType="fade"
                onRequestClose={closeApplyModal}
            >
                <View style={styles.modalMask}>
                    <View style={styles.modalCard}>
                        <ScrollView
                            keyboardShouldPersistTaps="handled"
                            showsVerticalScrollIndicator={false}
                        >
                            <Text style={styles.modalTitle}>发起申请</Text>
                            <Text style={styles.modalSubtitle}>选择申请类型并填写信息</Text>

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
                                    <Text style={styles.fieldLabel}>补卡日期（YYYY-MM-DD）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={form.date}
                                        onChangeText={value =>
                                            setForm(prev => ({...prev, date: value}))
                                        }
                                        placeholder="2026-01-01"
                                        placeholderTextColor="#94a3b8"
                                    />
                                    <View style={styles.clockRow}>
                                        <View style={styles.clockCol}>
                                            <Text style={styles.fieldLabel}>上班打卡（HH:mm）</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.checkInTime}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, checkInTime: value}))
                                                }
                                                placeholder="08:00"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                        <View style={styles.clockColLast}>
                                            <Text style={styles.fieldLabel}>下班打卡（HH:mm）</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.checkOutTime}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, checkOutTime: value}))
                                                }
                                                placeholder="17:00"
                                                placeholderTextColor="#94a3b8"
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
                                        placeholderTextColor="#94a3b8"
                                        multiline
                                    />
                                </>
                            ) : null}

                            {form.type === 'overtime' ? (
                                <>
                                    <Text style={styles.fieldLabel}>加班日期（YYYY-MM-DD）</Text>
                                    <TextInput
                                        style={styles.input}
                                        value={form.date}
                                        onChangeText={value =>
                                            setForm(prev => ({...prev, date: value}))
                                        }
                                        placeholder="2026-01-01"
                                        placeholderTextColor="#94a3b8"
                                    />
                                    <View style={styles.clockRow}>
                                        <View style={styles.clockCol}>
                                            <Text style={styles.fieldLabel}>开始时间（HH:mm）</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.startClock}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, startClock: value}))
                                                }
                                                placeholder="18:00"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                        <View style={styles.clockColLast}>
                                            <Text style={styles.fieldLabel}>结束时间（HH:mm）</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.endClock}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, endClock: value}))
                                                }
                                                placeholder="20:00"
                                                placeholderTextColor="#94a3b8"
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
                                        placeholderTextColor="#94a3b8"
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
                                        placeholderTextColor="#94a3b8"
                                    />
                                    <View style={styles.clockRow}>
                                        <View style={styles.clockCol}>
                                            <Text style={styles.fieldLabel}>开始日期</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.date}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, date: value}))
                                                }
                                                placeholder="2026-01-01"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                        <View style={styles.clockColLast}>
                                            <Text style={styles.fieldLabel}>结束日期</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.endDate}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, endDate: value}))
                                                }
                                                placeholder="2026-01-02"
                                                placeholderTextColor="#94a3b8"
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
                                        placeholderTextColor="#94a3b8"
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
                                            <TextInput
                                                style={styles.input}
                                                value={form.date}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, date: value}))
                                                }
                                                placeholder="2026-01-01"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                        <View style={styles.clockColLast}>
                                            <Text style={styles.fieldLabel}>开始时间</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.startClock}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, startClock: value}))
                                                }
                                                placeholder="09:00"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                    </View>
                                    <View style={styles.clockRow}>
                                        <View style={styles.clockCol}>
                                            <Text style={styles.fieldLabel}>结束日期</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.endDate}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, endDate: value}))
                                                }
                                                placeholder="2026-01-01"
                                                placeholderTextColor="#94a3b8"
                                            />
                                        </View>
                                        <View style={styles.clockColLast}>
                                            <Text style={styles.fieldLabel}>结束时间</Text>
                                            <TextInput
                                                style={styles.input}
                                                value={form.endClock}
                                                onChangeText={value =>
                                                    setForm(prev => ({...prev, endClock: value}))
                                                }
                                                placeholder="18:00"
                                                placeholderTextColor="#94a3b8"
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
                                        placeholderTextColor="#94a3b8"
                                        multiline
                                    />
                                </>
                            ) : null}

                            {formError ? (
                                <View style={[styles.errorBox, {marginTop: 12, marginBottom: 0}]}>
                                    <Text style={styles.errorText}>{formError}</Text>
                                </View>
                            ) : null}

                            <View style={styles.modalActionRow}>
                                <TouchableOpacity
                                    style={[styles.modalButton, styles.modalCancel]}
                                    onPress={closeApplyModal}
                                    disabled={submitting}
                                    activeOpacity={0.8}
                                >
                                    <Text style={styles.modalCancelText}>取消</Text>
                                </TouchableOpacity>
                                <TouchableOpacity
                                    style={[
                                        styles.modalButton,
                                        styles.modalConfirm,
                                        submitting && {opacity: 0.65},
                                    ]}
                                    onPress={handleSubmit}
                                    disabled={submitting}
                                    activeOpacity={0.85}
                                >
                                    {submitting ? (
                                        <ActivityIndicator size="small" color="#ffffff" />
                                    ) : (
                                        <Text style={styles.modalConfirmText}>提交申请</Text>
                                    )}
                                </TouchableOpacity>
                            </View>
                        </ScrollView>
                    </View>
                </View>
            </Modal>
        </View>
    );
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: '#f4f6fb',
    },
    scroll: {
        flex: 1,
    },
    content: {
        paddingHorizontal: 12,
        paddingTop: 10,
        paddingBottom: 96,
    },
    punchButton: {
        position: 'absolute',
        right: 18,
        bottom: 22,
        width: 58,
        height: 58,
        borderRadius: 29,
        backgroundColor: '#4f6ef7',
        justifyContent: 'center',
        alignItems: 'center',
        shadowColor: '#4f6ef7',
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
        color: '#ffffff',
    },
    overviewCard: {
        backgroundColor: '#4f6ef7',
        borderRadius: 14,
        padding: 12,
        marginBottom: 10,
        shadowColor: '#4f6ef7',
        shadowOffset: {width: 0, height: 5},
        shadowOpacity: 0.22,
        shadowRadius: 10,
        elevation: 3,
    },
    overviewTitle: {
        fontSize: 11.5,
        fontWeight: '600',
        color: 'rgba(255, 255, 255, 0.82)',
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
        color: '#ffffff',
    },
    overviewLabel: {
        marginTop: 2,
        fontSize: 10,
        color: 'rgba(255, 255, 255, 0.82)',
    },
    typeTabs: {
        flexDirection: 'row',
        backgroundColor: '#e8ecf7',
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
        backgroundColor: '#ffffff',
        shadowColor: '#0f172a',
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
        color: '#64748b',
    },
    typeTabTextActive: {
        color: '#4f6ef7',
    },
    noticeBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: '#ecfdf5',
        borderWidth: 1,
        borderColor: '#a7f3d0',
    },
    noticeText: {
        fontSize: 12,
        color: '#047857',
    },
    errorBox: {
        marginBottom: 8,
        paddingHorizontal: 10,
        paddingVertical: 6,
        borderRadius: 8,
        backgroundColor: '#fef2f2',
        borderWidth: 1,
        borderColor: '#fecaca',
    },
    errorText: {
        fontSize: 12,
        color: '#dc2626',
    },
    applyButton: {
        height: 36,
        borderRadius: 10,
        backgroundColor: '#4f6ef7',
        justifyContent: 'center',
        alignItems: 'center',
        marginBottom: 10,
        shadowColor: '#4f6ef7',
        shadowOffset: {width: 0, height: 4},
        shadowOpacity: 0.22,
        shadowRadius: 8,
        elevation: 3,
    },
    applyButtonText: {
        fontSize: 13.5,
        fontWeight: '700',
        color: '#ffffff',
    },
    loadingBox: {
        paddingVertical: 30,
        alignItems: 'center',
        backgroundColor: '#ffffff',
        borderRadius: 12,
        borderWidth: 1,
        borderColor: '#e9ecf3',
    },
    loadingText: {
        marginTop: 8,
        fontSize: 12,
        color: '#64748b',
    },
    recordCard: {
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: '#ffffff',
        borderRadius: 12,
        padding: 9,
        marginBottom: 7,
        borderWidth: 1,
        borderColor: '#e9ecf3',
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
        color: '#0f172a',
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
        color: '#64748b',
        lineHeight: 15,
    },
    recordDesc: {
        marginTop: 2,
        fontSize: 11.5,
        color: '#475569',
    },
    emptyBox: {
        paddingVertical: 28,
        paddingHorizontal: 16,
        borderRadius: 12,
        backgroundColor: '#ffffff',
        borderWidth: 1,
        borderColor: '#e9ecf3',
        alignItems: 'center',
    },
    emptyIcon: {
        fontSize: 26,
    },
    emptyTitle: {
        marginTop: 8,
        fontSize: 14,
        fontWeight: '700',
        color: '#334155',
    },
    emptyDesc: {
        marginTop: 4,
        fontSize: 12,
        color: '#94a3b8',
        textAlign: 'center',
        lineHeight: 17,
    },
    footerTip: {
        marginTop: 6,
        fontSize: 11,
        color: '#94a3b8',
        textAlign: 'center',
    },
    modalMask: {
        flex: 1,
        backgroundColor: 'rgba(15, 23, 42, 0.45)',
        justifyContent: 'center',
        alignItems: 'center',
        paddingHorizontal: 22,
        paddingVertical: 40,
    },
    modalCard: {
        width: '100%',
        maxWidth: 420,
        maxHeight: '100%',
        backgroundColor: '#ffffff',
        borderRadius: 18,
        padding: 20,
    },
    modalTitle: {
        fontSize: 17,
        fontWeight: '700',
        color: '#0f172a',
    },
    modalSubtitle: {
        marginTop: 4,
        fontSize: 12,
        color: '#64748b',
    },
    fieldLabel: {
        marginTop: 14,
        marginBottom: 6,
        fontSize: 12.5,
        fontWeight: '600',
        color: '#334155',
    },
    applyTypeRow: {
        flexDirection: 'row',
    },
    applyTypeChip: {
        flex: 1,
        height: 38,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: '#e2e8f0',
        backgroundColor: '#f8fafc',
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 6,
    },
    applyTypeChipActive: {
        borderColor: '#4f6ef7',
        backgroundColor: '#eef2ff',
    },
    applyTypeChipText: {
        fontSize: 12,
        fontWeight: '600',
        color: '#475569',
    },
    applyTypeChipTextActive: {
        color: '#4f6ef7',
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
        borderColor: '#e2e8f0',
        backgroundColor: '#f8fafc',
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 8,
        marginBottom: 8,
    },
    leaveTypeChipActive: {
        borderColor: '#7c3aed',
        backgroundColor: '#f5f3ff',
    },
    leaveTypeChipText: {
        fontSize: 12,
        fontWeight: '600',
        color: '#475569',
    },
    leaveTypeChipTextActive: {
        color: '#7c3aed',
    },
    input: {
        height: 44,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: '#e2e8f0',
        backgroundColor: '#f8fafc',
        paddingHorizontal: 12,
        fontSize: 14,
        color: '#0f172a',
    },
    inputMultiline: {
        height: 72,
        paddingTop: 10,
        textAlignVertical: 'top',
    },
    modalActionRow: {
        flexDirection: 'row',
        marginTop: 20,
        marginBottom: 4,
    },
    modalButton: {
        flex: 1,
        height: 44,
        borderRadius: 11,
        justifyContent: 'center',
        alignItems: 'center',
    },
    modalCancel: {
        backgroundColor: '#f1f5f9',
        marginRight: 10,
    },
    modalConfirm: {
        backgroundColor: '#4f6ef7',
    },
    modalCancelText: {
        fontSize: 14,
        fontWeight: '600',
        color: '#475569',
    },
    modalConfirmText: {
        fontSize: 14,
        fontWeight: '700',
        color: '#ffffff',
    },
});
