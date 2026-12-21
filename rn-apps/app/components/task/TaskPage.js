/**
 * 事务页
 * 顶部概览 + 待办 / 事务 两个分组：
 *  - 待办：对接 /api/todos，可新建、开始办理、完成、重新打开
 *  - 事务：对接当前项目 /api/projects/current 与项目事务列表，可新建、派生、更新状态
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import FormDrawer from '../common/FormDrawer';
import React, {useCallback, useEffect, useMemo, useState} from 'react';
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
import DateTimeField from '../common/DateTimeField';
import {periods, periodRange, todayText, todoPayload} from './todoPeriod';
import {projectApi, todoApi} from '../../api';

const todoActions = (status) => {
    if (status === 'CREATED') {
        return [
            {label: '开始办理', next: 'PROCESSING', primary: false},
            {label: '完成', next: 'COMPLETED', primary: true},
        ];
    }
    if (status === 'PROCESSING') {
        return [{label: '完成', next: 'COMPLETED', primary: true}];
    }
    if (status === 'COMPLETED') {
        return [{label: '重新打开', next: 'PROCESSING', primary: false}];
    }
    return [];
};

const taskActions = (status) => {
    if (status === 'TODO') {
        return [
            {label: '开始办理', next: 'IN_PROGRESS', primary: false},
            {label: '完成', next: 'COMPLETED', primary: true},
        ];
    }
    if (status === 'IN_PROGRESS') {
        return [{label: '完成', next: 'COMPLETED', primary: true}];
    }
    return [];
};

const flattenTasks = (nodes, depth = 0, acc = []) => {
    (Array.isArray(nodes) ? nodes : []).forEach(node => {
        acc.push({...node, depth});
        if (Array.isArray(node.children) && node.children.length) {
            flattenTasks(node.children, depth + 1, acc);
        }
    });
    return acc;
};

function changeDates(setForm, key, value) {
    setForm(prev => ({
        ...prev,
        [key]: value,
        ...(key === 'startDate' && prev.endDate && prev.endDate < value ? {endDate: value} : {}),
    }));
}

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

const RELATION_TYPES = [
    {value: 'CHILD', label: '子事务'},
    {value: 'BRANCH', label: '分支事务'},
];

export default function TaskPage() {
    const {styles, colors} = useThemeStyles(createStyles);
    const TODO_STATUS = {
        CREATED: {label: '已创建', color: colors.accent, bg: colors.tint},
        PROCESSING: {label: '办理中', color: colors.warning, bg: colors.warningBg},
        COMPLETED: {label: '已完结', color: colors.success, bg: colors.successBg},
    };
    const TASK_STATUS = {
        TODO: {label: '待处理', color: colors.muted, bg: colors.subtle},
        IN_PROGRESS: {label: '进行中', color: colors.warning, bg: colors.warningBg},
        COMPLETED: {label: '已完成', color: colors.success, bg: colors.successBg},
        CANCELLED: {label: '已取消', color: colors.danger, bg: colors.dangerBg},
    };
    const [tab, setTab] = useState('todo');
    const [todos, setTodos] = useState([]);
    const [tasks, setTasks] = useState([]);
    // 顶级事务 ID -> 是否展开其子事务，默认全部折叠
    const [expandedTaskIds, setExpandedTaskIds] = useState({});
    const [project, setProject] = useState(null);
    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');
    const [busyId, setBusyId] = useState(null);

    const [modalVisible, setModalVisible] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [editing, setEditing] = useState(null);
    const [form, setForm] = useState({});
    const [formError, setFormError] = useState('');
    const [today, setToday] = useState(todayText);
    const setField = (key, value) => setForm(prev => ({...prev, [key]: value}));

    // 新建事务
    const [staffList, setStaffList] = useState([]);
    const [taskModalVisible, setTaskModalVisible] = useState(false);
    const [taskSubmitting, setTaskSubmitting] = useState(false);
    const [taskFormError, setTaskFormError] = useState('');
    const [taskForm, setTaskForm] = useState({
        name: '',
        description: '',
        startDate: '',
        endDate: '',
        parentId: null,
        parentName: '',
        relationType: 'CHILD',
    });

    // 查看事务详情
    const [detailVisible, setDetailVisible] = useState(false);
    const [detailLoading, setDetailLoading] = useState(false);
    const [detailError, setDetailError] = useState('');
    const [detailTask, setDetailTask] = useState(null);

    const fetchAll = useCallback(async (isRefresh = false) => {
        if (isRefresh) {
            setRefreshing(true);
        } else {
            setLoading(true);
        }
        setError('');
        const errors = [];

        const [todoRes, projectRes, staffRes] = await Promise.allSettled([
            todoApi.list(),
            projectApi.current(),
            projectApi.staffOptions(),
        ]);

        if (staffRes.status === 'fulfilled') {
            setStaffList(Array.isArray(staffRes.value) ? staffRes.value : []);
        }

        if (todoRes.status === 'fulfilled') {
            setTodos(Array.isArray(todoRes.value) ? todoRes.value : []);
        } else {
            errors.push('待办加载失败');
        }

        let currentProject = null;
        if (projectRes.status === 'fulfilled') {
            currentProject = projectRes.value || null;
            setProject(currentProject);
        } else {
            errors.push('项目信息加载失败');
        }

        if (currentProject && currentProject.id) {
            try {
                const list = await projectApi.tasks(currentProject.id);
                setTasks(flattenTasks(list));
            } catch (e) {
                setTasks([]);
                errors.push('事务加载失败');
            }
        } else {
            setTasks([]);
        }

        if (errors.length) {
            setError(`${errors.join('，')}，请稍后下拉刷新重试`);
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

    const flashNotice = msg => {
        setNotice(msg);
        setError('');
    };

    const handleTodoStatus = async (todo, nextStatus) => {
        setBusyId(todo.id);
        setError('');
        try {
            const updated = await todoApi.updateStatus(todo.id, nextStatus);
            const statusLabel = TODO_STATUS[nextStatus]?.label || nextStatus;
            setTodos(prev =>
                prev.map(item =>
                    item.id === todo.id
                        ? {...item, ...(updated || {}), status: nextStatus}
                        : item,
                ),
            );
            const syncMsg = updated?.taskSyncMessage ? `（${updated.taskSyncMessage}）` : '';
            flashNotice(`待办「${todo.title}」已更新为${statusLabel}${syncMsg}`);
            if (nextStatus === 'COMPLETED') {
                // 绑定事务可能被同步完结，顺带刷新事务列表
                fetchAll(true);
            }
        } catch (e) {
            setError(e?.message || '更新待办状态失败');
        } finally {
            setBusyId(null);
        }
    };

    const handleTaskStatus = async (task, nextStatus) => {
        setBusyId(`task-${task.id}`);
        setError('');
        try {
            await projectApi.updateTaskStatus(task.id, nextStatus);
            const statusLabel = TASK_STATUS[nextStatus]?.label || nextStatus;
            setTasks(prev =>
                prev.map(item =>
                    item.id === task.id ? {...item, status: nextStatus} : item,
                ),
            );
            setDetailTask(prev =>
                prev && prev.id === task.id ? {...prev, status: nextStatus} : prev,
            );
            flashNotice(`事务「${task.name}」已更新为${statusLabel}`);
        } catch (e) {
            setError(e?.message || '更新事务状态失败');
        } finally {
            setBusyId(null);
        }
    };

    useEffect(() => {
        let lastDay = todayText();
        const checkDay = () => {
            const day = todayText();
            if (lastDay !== day) {
                lastDay = day;
                setToday(day);
                fetchAll(true);
            }
        };
        const timer = setInterval(checkDay, 30000);
        const subscription = AppState.addEventListener('change', state => {
            if (state === 'active') {
                checkDay();
            }
        });
        return () => {
            clearInterval(timer);
            subscription.remove();
        };
    }, [fetchAll]);

    const openTodo = (item = null) => {
        setEditing(item);
        setToday(todayText());
        setForm({
            title: item?.title || '',
            description: item?.description || '',
            category: item?.category || '',
            repeatType: item?.repeatType || 'ONCE',
            startDate: item?.startDate || '',
            endDate: item?.endDate || '',
        });
        setFormError('');
        setModalVisible(true);
    };

    const saveTodo = async () => {
        setFormError('');
        try {
            const payload = todoPayload(form, editing, todayText());
            setSubmitting(true);
            const saved = editing
                ? await todoApi.update(editing.id, payload)
                : await todoApi.create(payload);
            setModalVisible(false);
            flashNotice(`待办「${payload.title}」已${editing ? '更新' : '创建'}`);
            if (saved?.id) {
                setTodos(prev => [saved, ...prev.filter(item => item.id !== saved.id)]);
            } else {
                fetchAll(true);
            }
            setTab('todo');
        } catch (e) {
            setFormError(e?.message || '待办保存失败');
        } finally {
            setSubmitting(false);
        }
    };

    const staffName = id => {
        if (id == null) {
            return '—';
        }
        const found = staffList.find(staff => staff.id === id);
        return found ? found.name || found.username || `职员 #${id}` : `职员 #${id}`;
    };

    const participantNames = ids => {
        if (!Array.isArray(ids) || ids.length === 0) {
            return '—';
        }
        return ids.map(staffName).join('、');
    };

    const canCreateTask = !!project && project.id && project.status === 'ACTIVE';

    const openTaskModal = () => {
        if (!project || !project.id) {
            setError('请先在后台或 Web 端选择当前项目，再新建事务');
            return;
        }
        if (project.status !== 'ACTIVE') {
            setError('当前项目不是进行中状态，不能新建事务');
            return;
        }
        setError('');
        setTaskFormError('');
        setTaskForm({
            name: '',
            description: '',
            startDate: todayText(),
            endDate: todayText(),
            parentId: null,
            parentName: '',
            relationType: 'CHILD',
        });
        setTaskModalVisible(true);
    };

    const canDeriveTask = task => canCreateTask && task;

    const openDeriveTaskModal = parentTask => {
        if (!parentTask) {
            return;
        }
        if (!project || !project.id) {
            setError('请先在后台或 Web 端选择当前项目，再派生事务');
            return;
        }
        if (project.status !== 'ACTIVE') {
            setError('当前项目不是进行中状态，不能派生事务');
            return;
        }
        setError('');
        setTaskFormError('');
        setTaskForm({
            name: '',
            description: '',
            startDate: todayText(),
            endDate: todayText(),
            parentId: parentTask.id,
            parentName: parentTask.name || `事务 #${parentTask.id}`,
            relationType: 'CHILD',
        });
        setDetailVisible(false);
        setDetailError('');
        setTaskModalVisible(true);
    };

    const handleCreateTask = async () => {
        setTaskFormError('');
        if (!project || !project.id) {
            setTaskFormError('请先选择当前项目');
            return;
        }
        if (project.status !== 'ACTIVE') {
            setTaskFormError('当前项目不是进行中状态，不能新建事务');
            return;
        }
        const name = String(taskForm.name || '').trim();
        if (!name) {
            setTaskFormError('请填写事务名称');
            return;
        }
        const startDate = String(taskForm.startDate || '').trim();
        const endDate = String(taskForm.endDate || '').trim();
        if (startDate && !DATE_RE.test(startDate)) {
            setTaskFormError('开始日期格式应为 YYYY-MM-DD');
            return;
        }
        if (endDate && !DATE_RE.test(endDate)) {
            setTaskFormError('结束日期格式应为 YYYY-MM-DD');
            return;
        }
        if (startDate && endDate && endDate < startDate) {
            setTaskFormError('结束日期不能早于开始日期');
            return;
        }
        const payload = {projectId: project.id, name};
        const parentId = taskForm.parentId;
        const isDerive = parentId != null;
        if (isDerive) {
            payload.parentId = parentId;
            payload.relationType = taskForm.relationType || 'CHILD';
        }
        const description = String(taskForm.description || '').trim();
        if (description) {
            payload.description = description;
        }
        if (startDate) {
            payload.startDate = startDate;
        }
        if (endDate) {
            payload.endDate = endDate;
        }
        setTaskSubmitting(true);
        try {
            await projectApi.createTask(payload);
            setTaskModalVisible(false);
            setTab('task');
            if (isDerive) {
                // 展开派生事务所属的顶级事务分组，便于直接看到新派生的事务
                let root = tasks.find(item => item.id === parentId);
                let guard = 0;
                while (root && root.parentId != null && guard < 50) {
                    const parent = tasks.find(item => item.id === root.parentId);
                    if (!parent) {
                        break;
                    }
                    root = parent;
                    guard += 1;
                }
                if (root?.id != null) {
                    setExpandedTaskIds(prev => ({...prev, [root.id]: true}));
                }
                flashNotice(`已派生事务「${name}」`);
            } else {
                flashNotice(`事务「${name}」已创建`);
            }
            fetchAll(true);
        } catch (e) {
            setTaskFormError(
                e?.message || (isDerive ? '派生事务失败' : '创建事务失败'),
            );
        } finally {
            setTaskSubmitting(false);
        }
    };

    const openTaskDetail = async task => {
        setDetailVisible(true);
        setDetailTask(task);
        setDetailError('');
        setDetailLoading(true);
        try {
            const detail = await projectApi.taskTree(task.id);
            if (detail) {
                setDetailTask(detail);
            }
        } catch (e) {
            setDetailError(e?.message || '查看事务详情失败');
        } finally {
            setDetailLoading(false);
        }
    };

    const closeTaskDetail = () => {
        setDetailVisible(false);
        setDetailError('');
    };

    const processingCount = todos.filter(item => item.status === 'PROCESSING').length;
    const doneCount = todos.filter(item => item.status === 'COMPLETED').length;

    const detailMeta = detailTask
        ? TASK_STATUS[detailTask.status] || {
              label: detailTask.status || '未知',
              color: colors.muted,
              bg: colors.subtle,
          }
        : null;
    const detailActions = detailTask ? taskActions(detailTask.status) : [];
    const detailBusy = detailTask ? busyId === `task-${detailTask.id}` : false;
    const detailChildren = detailTask ? flattenTasks(detailTask.children || []) : [];

    // 按顶级事务分组：flattenTasks 深度优先顺序中，顶级之后的 depth > 0 项属于该顶级事务的子事务
    const taskGroups = useMemo(() => {
        const groups = [];
        let current = null;
        tasks.forEach(item => {
            if (item.depth === 0) {
                current = {root: item, children: []};
                groups.push(current);
            } else if (current) {
                current.children.push(item);
            }
        });
        return groups;
    }, [tasks]);

    const taskChildCount = useMemo(() => {
        const counts = {};
        taskGroups.forEach(group => {
            counts[group.root.id] = group.children.length;
        });
        return counts;
    }, [taskGroups]);

    const visibleTasks = useMemo(() => {
        const list = [];
        taskGroups.forEach(group => {
            list.push(group.root);
            if (expandedTaskIds[group.root.id]) {
                list.push(...group.children);
            }
        });
        return list;
    }, [taskGroups, expandedTaskIds]);

    const toggleTaskExpanded = taskId => {
        setExpandedTaskIds(prev => ({...prev, [taskId]: !prev[taskId]}));
    };

    return (
        <View style={styles.container}>
            <View style={styles.fixedHeader}>
                {/* 概览 */}
                <View style={styles.overviewRow}>
                    <View style={styles.overviewCard}>
                        <Text style={styles.overviewValue}>{todos.length}</Text>
                        <Text style={styles.overviewLabel}>待办总数</Text>
                    </View>
                    <View style={styles.overviewCard}>
                        <Text style={[styles.overviewValue, {color: colors.warning}]}>
                            {processingCount}
                        </Text>
                        <Text style={styles.overviewLabel}>办理中</Text>
                    </View>
                    <View style={styles.overviewCard}>
                        <Text style={[styles.overviewValue, {color: colors.success}]}>
                            {doneCount}
                        </Text>
                        <Text style={styles.overviewLabel}>待办已完结</Text>
                    </View>
                </View>

                {/* 待办 / 事务 切换 */}
                <View style={styles.segment}>
                    <TouchableOpacity
                        style={[styles.segmentItem, tab === 'todo' && styles.segmentItemActive]}
                        onPress={() => setTab('todo')}
                        activeOpacity={0.8}
                    >
                        <Text style={[styles.segmentText, tab === 'todo' && styles.segmentTextActive]}>
                            待办 {todos.length ? `(${todos.length})` : ''}
                        </Text>
                    </TouchableOpacity>
                    <TouchableOpacity
                        style={[styles.segmentItem, tab === 'task' && styles.segmentItemActive]}
                        onPress={() => setTab('task')}
                        activeOpacity={0.8}
                    >
                        <Text style={[styles.segmentText, tab === 'task' && styles.segmentTextActive]}>
                            事务 {tasks.length ? `(${tasks.length})` : ''}
                        </Text>
                    </TouchableOpacity>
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

                {!loading && (tab === 'todo' ? (
                    <TouchableOpacity
                        style={styles.addButton}
                        onPress={() => openTodo()}
                        activeOpacity={0.85}
                    >
                        <Text style={styles.addButtonText}>＋ 新建待办</Text>
                    </TouchableOpacity>
                ) : (
                    <View style={styles.projectCard}>
                        <View style={styles.projectInfo}>
                            <Text style={styles.projectName} numberOfLines={1}>
                                {project?.name || '未选择当前项目'}
                            </Text>
                            <Text style={styles.projectMeta} numberOfLines={1}>
                                {project
                                    ? `${project.code ? `${project.code} · ` : ''}状态：${project.status || '—'}`
                                    : '请先在后台或 Web 端选择当前项目'}
                            </Text>
                        </View>
                        <TouchableOpacity
                            style={[
                                styles.createTaskButton,
                                !canCreateTask && styles.createTaskButtonMuted,
                            ]}
                            onPress={openTaskModal}
                            activeOpacity={0.85}
                        >
                            <Text style={styles.createTaskButtonText}>＋ 新建</Text>
                        </TouchableOpacity>
                    </View>
                ))}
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
                        <Text style={styles.loadingText}>正在加载事务数据…</Text>
                    </View>
                ) : tab === 'todo' ? (
                    <>
                        {todos.length === 0 ? (
                            <View style={styles.emptyBox}>
                                <Text style={styles.emptyIcon}>🗂️</Text>
                                <Text style={styles.emptyTitle}>暂无待办</Text>
                                <Text style={styles.emptyDesc}>
                                    点击上方「新建待办」记录需要处理的事项
                                </Text>
                            </View>
                        ) : (
                            todos.map(item => {
                                const meta =
                                    TODO_STATUS[item.status] || {
                                        label: item.status || '未知',
                                        color: colors.muted,
                                        bg: colors.subtle,
                                    };
                                const actions = todoActions(item.status);
                                const busy = busyId === item.id;
                                return (
                                    <View key={item.id} style={styles.card}>
                                        <View style={styles.cardHeader}>
                                            <Text style={styles.cardTitle} numberOfLines={2}>
                                                {item.title}
                                            </Text>
                                            <View style={[styles.badge, {backgroundColor: meta.bg}]}>
                                                <Text style={[styles.badgeText, {color: meta.color}]}>
                                                    {meta.label}
                                                </Text>
                                            </View>
                                        </View>

                                        {item.description ? (
                                            <Text style={styles.cardDesc} numberOfLines={1}>
                                                {item.description}
                                            </Text>
                                        ) : null}

                                        <View style={styles.metaRow}>
                                            <Text style={styles.periodTag}>{periods[item.repeatType] || '一次性'}</Text>
                                            {item.category ? (
                                                <Text style={styles.metaTag}>分类：{item.category}</Text>
                                            ) : null}
                                            {item.taskName ? (
                                                <Text style={styles.metaTag}>事务：{item.taskName}</Text>
                                            ) : null}
                                            {item.startDate || item.endDate ? (
                                                <Text style={styles.metaTag}>
                                                    {item.startDate || '—'} ~ {item.endDate || '—'}
                                                </Text>
                                            ) : null}
                                        </View>

                                        {actions.length > 0 ? (
                                            <View style={styles.actionRow}>
                                                <TouchableOpacity
                                                    style={styles.actionButton}
                                                    onPress={() => openTodo(item)}
                                                    disabled={busy}
                                                >
                                                    <Text style={styles.actionText}>编辑</Text>
                                                </TouchableOpacity>
                                                <View style={styles.actionLead} />
                                                {actions.map(action => (
                                                    <TouchableOpacity
                                                        key={action.next}
                                                        style={[
                                                            styles.actionButton,
                                                            action.primary && styles.actionButtonPrimary,
                                                            busy && styles.actionButtonDisabled,
                                                        ]}
                                                        onPress={() => handleTodoStatus(item, action.next)}
                                                        disabled={busy}
                                                        activeOpacity={0.8}
                                                    >
                                                        {busy ? (
                                                            <ActivityIndicator
                                                                size="small"
                                                                color={action.primary ? colors.onPrimary : colors.accent}
                                                            />
                                                        ) : (
                                                            <Text
                                                                style={[
                                                                    styles.actionText,
                                                                    action.primary && styles.actionTextPrimary,
                                                                ]}
                                                            >
                                                                {action.label}
                                                            </Text>
                                                        )}
                                                    </TouchableOpacity>
                                                ))}
                                            </View>
                                        ) : null}
                                    </View>
                                );
                            })
                        )}
                    </>
                ) : (
                    <>
                        {tasks.length === 0 ? (
                            <View style={styles.emptyBox}>
                                <Text style={styles.emptyIcon}>📌</Text>
                                <Text style={styles.emptyTitle}>暂无事务</Text>
                                <Text style={styles.emptyDesc}>
                                    {project
                                        ? '当前项目下没有可查看的事务'
                                        : '选择当前项目后，这里会显示项目事务'}
                                </Text>
                            </View>
                        ) : (
                            visibleTasks.map(task => {
                                const meta =
                                    TASK_STATUS[task.status] || {
                                        label: task.status || '未知',
                                        color: colors.muted,
                                        bg: colors.subtle,
                                    };
                                const actions = taskActions(task.status);
                                const busy = busyId === `task-${task.id}`;
                                return (
                                    <View
                                        key={task.id}
                                        style={[
                                            styles.card,
                                            task.depth > 0 && {marginLeft: Math.min(task.depth, 3) * 14},
                                        ]}
                                    >
                                        <View style={styles.cardHeader}>
                                            <Text style={styles.cardTitle} numberOfLines={2}>
                                                {task.depth > 0 ? '└ ' : ''}
                                                {task.name}
                                                {task.relationType === 'BRANCH'
                                                    ? '（分支）'
                                                    : ''}
                                            </Text>
                                            <View style={[styles.badge, {backgroundColor: meta.bg}]}>
                                                <Text style={[styles.badgeText, {color: meta.color}]}>
                                                    {meta.label}
                                                </Text>
                                            </View>
                                        </View>

                                        {task.description ? (
                                            <Text style={styles.cardDesc} numberOfLines={1}>
                                                {task.description}
                                            </Text>
                                        ) : null}

                                        {task.startDate || task.endDate ? (
                                            <View style={styles.metaRow}>
                                                <Text style={styles.metaTag}>
                                                    计划：{task.startDate || '—'} ~ {task.endDate || '—'}
                                                </Text>
                                            </View>
                                        ) : null}

                                        <View style={styles.actionRow}>
                                            <View style={styles.actionLead}>
                                                {task.depth === 0 &&
                                                (taskChildCount[task.id] || 0) > 0 ? (
                                                    <TouchableOpacity
                                                        style={styles.expandInline}
                                                        onPress={() => toggleTaskExpanded(task.id)}
                                                        activeOpacity={0.75}
                                                    >
                                                        <Text style={styles.expandInlineText}>
                                                            {expandedTaskIds[task.id]
                                                                ? '收起子事务 ▲'
                                                                : `展开子事务（${taskChildCount[task.id]}）▼`}
                                                        </Text>
                                                    </TouchableOpacity>
                                                ) : null}
                                            </View>
                                            {canDeriveTask(task) ? (
                                                <TouchableOpacity
                                                    style={styles.actionButton}
                                                    onPress={() => openDeriveTaskModal(task)}
                                                    activeOpacity={0.8}
                                                >
                                                    <Text style={styles.actionText}>派生</Text>
                                                </TouchableOpacity>
                                            ) : null}
                                            <TouchableOpacity
                                                style={[styles.actionButton, styles.viewActionButton]}
                                                onPress={() => openTaskDetail(task)}
                                                activeOpacity={0.8}
                                            >
                                                <Text style={[styles.actionText, styles.viewActionText]}>
                                                    查看
                                                </Text>
                                            </TouchableOpacity>
                                            {actions.map(action => (
                                                <TouchableOpacity
                                                    key={action.next}
                                                    style={[
                                                        styles.actionButton,
                                                        action.primary && styles.actionButtonPrimary,
                                                        busy && styles.actionButtonDisabled,
                                                    ]}
                                                    onPress={() => handleTaskStatus(task, action.next)}
                                                    disabled={busy}
                                                    activeOpacity={0.8}
                                                >
                                                    {busy ? (
                                                        <ActivityIndicator
                                                            size="small"
                                                            color={action.primary ? colors.onPrimary : colors.accent}
                                                        />
                                                    ) : (
                                                        <Text
                                                            style={[
                                                                styles.actionText,
                                                                action.primary && styles.actionTextPrimary,
                                                            ]}
                                                        >
                                                            {action.label}
                                                        </Text>
                                                    )}
                                                </TouchableOpacity>
                                            ))}
                                        </View>
                                    </View>
                                );
                            })
                        )}
                    </>
                )}

                <Text style={styles.footerTip}>下拉可刷新最新数据</Text>
            </ScrollView>

            {/* 新建和编辑待办 */}
            <FormDrawer
                visible={modalVisible}
                title={editing ? '编辑待办' : '新建待办'}
                error={formError}
                submitting={submitting}
                onClose={() => setModalVisible(false)}
                onSubmit={saveTodo}
                submitLabel={editing ? '保存' : '创建'}
            >
                <Text style={styles.fieldLabel}>标题</Text>
                <TextInput
                    style={styles.input}
                    value={form.title}
                    onChangeText={value => setField('title', value)}
                    placeholder="请输入待办标题"
                    placeholderTextColor={colors.hint}
                    editable={!submitting}
                    maxLength={200}
                />

                <Text style={styles.fieldLabel}>描述</Text>
                <TextInput
                    style={[styles.input, styles.inputMultiline]}
                    value={form.description}
                    onChangeText={value => setField('description', value)}
                    placeholder="补充事项说明（可选）"
                    placeholderTextColor={colors.hint}
                    multiline
                    editable={!submitting}
                    maxLength={5000}
                />

                <Text style={styles.fieldLabel}>分类</Text>
                <TextInput
                    style={styles.input}
                    value={form.category}
                    onChangeText={value => setField('category', value)}
                    placeholder="如：安全、生产（可选）"
                    placeholderTextColor={colors.hint}
                    editable={!submitting}
                    maxLength={100}
                />

                <Text style={styles.fieldLabel}>重复周期</Text>
                <View style={styles.segment} accessibilityRole="radiogroup">
                    {Object.entries(periods).map(([key, label]) => {
                        const active = form.repeatType === key;
                        return (
                            <TouchableOpacity
                                key={key}
                                accessibilityRole="radio"
                                accessibilityState={{checked: active}}
                                style={[styles.segmentItem, styles.periodButton, active && styles.segmentItemActive]}
                                disabled={submitting}
                                onPress={() => setField('repeatType', key)}
                            >
                                <Text style={[styles.segmentText, active && styles.segmentTextActive]}>{label}</Text>
                            </TouchableOpacity>
                        );
                    })}
                </View>
                {form.repeatType === 'ONCE' ? (
                    <View style={styles.datePair}>
                        {['startDate', 'endDate'].map(key => (
                            <View key={key} style={styles.dateField}>
                                <Text style={styles.fieldLabel}>{key === 'startDate' ? '开始' : '结束'}日期（选填）</Text>
                                <DateTimeField
                                    label={key === 'startDate' ? '开始日期' : '结束日期'}
                                    value={form[key]}
                                    clearable
                                    disabled={submitting}
                                    minimumDate={key === 'endDate' ? form.startDate : undefined}
                                    onChange={value => changeDates(setForm, key, value)}
                                />
                            </View>
                        ))}
                    </View>
                ) : (
                    <View style={styles.periodPreview}>
                        <Text style={styles.periodTag}>{periodRange(form.repeatType, today).join(' 至 ')}</Text>
                        <Text style={styles.modalSubtitle}>
                            {form.repeatType === 'WEEKLY' ? '每周一' : '每月 1 日'}零点更新日期，状态恢复为「已创建」
                        </Text>
                    </View>
                )}
            </FormDrawer>

            {/* 新建和派生事务 */}
            <FormDrawer
                visible={taskModalVisible}
                title={taskForm.parentId != null ? '派生事务' : '新建事务'}
                subtitle={taskForm.parentId != null
                    ? `父事务「${taskForm.parentName}」，负责人默认为当前登录人`
                    : `当前项目「${project?.name || '—'}」，负责人默认为当前登录人`}
                error={taskFormError}
                submitting={taskSubmitting}
                onClose={() => setTaskModalVisible(false)}
                onSubmit={handleCreateTask}
                submitLabel={taskForm.parentId != null ? '确认派生' : '创建'}
            >
                {taskForm.parentId != null ? (
                    <>
                        <Text style={styles.fieldLabel}>派生方式</Text>
                        <View style={styles.relationRow}>
                            {RELATION_TYPES.map(item => {
                                const active =
                                    taskForm.relationType === item.value;
                                return (
                                    <TouchableOpacity
                                        key={item.value}
                                        style={[
                                            styles.relationChip,
                                            active &&
                                                styles.relationChipActive,
                                        ]}
                                        onPress={() =>
                                            setTaskForm(prev => ({
                                                ...prev,
                                                relationType: item.value,
                                            }))
                                        }
                                        disabled={taskSubmitting}
                                        activeOpacity={0.8}
                                    >
                                        <Text
                                            style={[
                                                styles.relationChipText,
                                                active &&
                                                    styles.relationChipTextActive,
                                            ]}
                                        >
                                            {item.label}
                                        </Text>
                                    </TouchableOpacity>
                                );
                            })}
                        </View>
                    </>
                ) : null}

                <Text style={styles.fieldLabel}>事务名称</Text>
                <TextInput
                    style={styles.input}
                    value={taskForm.name}
                    onChangeText={value =>
                        setTaskForm(prev => ({...prev, name: value}))
                    }
                    placeholder="请输入事务名称"
                    placeholderTextColor={colors.hint}
                    editable={!taskSubmitting}
                    maxLength={200}
                />

                <Text style={styles.fieldLabel}>事务描述</Text>
                <TextInput
                    style={[styles.input, styles.inputMultiline]}
                    value={taskForm.description}
                    onChangeText={value =>
                        setTaskForm(prev => ({...prev, description: value}))
                    }
                    placeholder="补充事务说明（可选）"
                    placeholderTextColor={colors.hint}
                    multiline
                    editable={!taskSubmitting}
                    maxLength={500}
                />

                {['startDate', 'endDate'].map(key => {
                    const label = key === 'startDate' ? '开始日期' : '结束日期';
                    return (
                        <View key={key}>
                            <Text style={styles.fieldLabel}>{label}</Text>
                            <DateTimeField
                                label={label}
                                value={taskForm[key]}
                                clearable
                                disabled={taskSubmitting}
                                minimumDate={key === 'endDate' ? taskForm.startDate : undefined}
                                onChange={value => changeDates(setTaskForm, key, value)}
                            />
                        </View>
                    );
                })}
            </FormDrawer>

            {/* 查看事务详情弹窗 */}
            <Modal
                visible={detailVisible}
                transparent
                animationType="fade"
                onRequestClose={closeTaskDetail}
            >
                <View style={styles.modalMask}>
                    <View style={styles.modalCard}>
                        <View style={styles.detailHeader}>
                            <Text
                                style={[styles.modalTitle, {flex: 1, marginRight: 10}]}
                                numberOfLines={2}
                            >
                                {detailTask?.name || '事务详情'}
                            </Text>
                            {detailMeta ? (
                                <View
                                    style={[styles.badge, {backgroundColor: detailMeta.bg}]}
                                >
                                    <Text
                                        style={[styles.badgeText, {color: detailMeta.color}]}
                                    >
                                        {detailMeta.label}
                                    </Text>
                                </View>
                            ) : null}
                        </View>
                        <ScrollView showsVerticalScrollIndicator={false}>
                            {detailLoading ? (
                                <View style={styles.detailLoadingRow}>
                                    <ActivityIndicator size="small" color={colors.accent} />
                                    <Text style={styles.detailLoadingText}>正在获取事务详情…</Text>
                                </View>
                            ) : null}
                            {detailError ? (
                                <View style={[styles.errorBox, {marginTop: 10, marginBottom: 0}]}>
                                    <Text style={styles.errorText}>{detailError}</Text>
                                </View>
                            ) : null}

                            {detailTask ? (
                                <>
                                    <Text style={styles.detailSectionTitle}>事务信息</Text>
                                    <View style={styles.detailRow}>
                                        <Text style={styles.detailLabel}>负责人</Text>
                                        <Text style={styles.detailValue}>
                                            {staffName(detailTask.ownerStaffId)}
                                        </Text>
                                    </View>
                                    <View style={styles.detailRow}>
                                        <Text style={styles.detailLabel}>参与人</Text>
                                        <Text style={styles.detailValue}>
                                            {participantNames(detailTask.participantStaffIds)}
                                        </Text>
                                    </View>
                                    <View style={styles.detailRow}>
                                        <Text style={styles.detailLabel}>计划时间</Text>
                                        <Text style={styles.detailValue}>
                                            {detailTask.startDate || '—'} ~{' '}
                                            {detailTask.endDate || '—'}
                                        </Text>
                                    </View>
                                    {detailTask.parentId != null ? (
                                        <View style={styles.detailRow}>
                                            <Text style={styles.detailLabel}>父事务</Text>
                                            <Text style={styles.detailValue}>
                                                #{detailTask.parentId}
                                            </Text>
                                        </View>
                                    ) : null}

                                    {detailTask.description ? (
                                        <>
                                            <Text style={styles.detailSectionTitle}>事务描述</Text>
                                            <Text style={styles.detailDesc}>
                                                {detailTask.description}
                                            </Text>
                                        </>
                                    ) : null}

                                    <Text style={styles.detailSectionTitle}>
                                        子事务
                                        {detailChildren.length
                                            ? `（${detailChildren.length}）`
                                            : ''}
                                    </Text>
                                    {detailChildren.length === 0 ? (
                                        <Text style={styles.detailEmpty}>暂无子事务</Text>
                                    ) : (
                                        detailChildren.map(child => {
                                            const childMeta = TASK_STATUS[child.status] || {
                                                label: child.status || '未知',
                                                color: colors.muted,
                                                bg: colors.subtle,
                                            };
                                            return (
                                                <View key={child.id} style={styles.childRow}>
                                                    <Text
                                                        style={[
                                                            styles.childName,
                                                            child.depth > 0 && {
                                                                marginLeft:
                                                                    Math.min(child.depth, 3) * 12,
                                                            },
                                                        ]}
                                                        numberOfLines={1}
                                                    >
                                                        {child.depth > 0 ? '└ ' : ''}
                                                        {child.name}
                                                    </Text>
                                                    <View
                                                        style={[
                                                            styles.badge,
                                                            {backgroundColor: childMeta.bg},
                                                        ]}
                                                    >
                                                        <Text
                                                            style={[
                                                                styles.badgeText,
                                                                {color: childMeta.color},
                                                            ]}
                                                        >
                                                            {childMeta.label}
                                                        </Text>
                                                    </View>
                                                </View>
                                            );
                                        })
                                    )}
                                </>
                            ) : null}

                        </ScrollView>
                        {detailTask && (canDeriveTask(detailTask) || detailActions.length > 0) ? (
                            <View style={styles.actionRow}>
                                <View style={styles.actionLead} />
                                {canDeriveTask(detailTask) ? (
                                    <TouchableOpacity
                                        style={[styles.actionButton, styles.viewActionButton]}
                                        onPress={() => openDeriveTaskModal(detailTask)}
                                        activeOpacity={0.8}
                                    >
                                        <Text style={styles.actionText}>派生</Text>
                                    </TouchableOpacity>
                                ) : null}
                                {detailActions.map(action => (
                                    <TouchableOpacity
                                        key={action.next}
                                        style={[
                                            styles.actionButton,
                                            action.primary && styles.actionButtonPrimary,
                                            detailBusy && styles.actionButtonDisabled,
                                        ]}
                                        onPress={() => handleTaskStatus(detailTask, action.next)}
                                        disabled={detailBusy}
                                        activeOpacity={0.8}
                                    >
                                        {detailBusy ? (
                                            <ActivityIndicator
                                                size="small"
                                                color={action.primary ? colors.onPrimary : colors.accent}
                                            />
                                        ) : (
                                            <Text
                                                style={[
                                                    styles.actionText,
                                                    action.primary && styles.actionTextPrimary,
                                                ]}
                                            >
                                                {action.label}
                                            </Text>
                                        )}
                                    </TouchableOpacity>
                                ))}
                            </View>
                        ) : null}

                        <TouchableOpacity
                            style={styles.detailCloseButton}
                            onPress={closeTaskDetail}
                            activeOpacity={0.85}
                        >
                            <Text style={styles.detailCloseText}>关闭</Text>
                        </TouchableOpacity>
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
    scroll: {
        flex: 1,
    },
    fixedHeader: {
        paddingHorizontal: 10,
        paddingTop: 8,
    },
    content: {
        paddingHorizontal: 10,
        paddingBottom: 12,
    },
    overviewRow: {
        flexDirection: 'row',
        backgroundColor: colors.card,
        borderRadius: 10,
        borderWidth: 1,
        borderColor: colors.border,
        paddingVertical: 6,
        paddingHorizontal: 4,
        marginBottom: 8,
    },
    overviewCard: {
        flex: 1,
        flexDirection: 'row',
        justifyContent: 'center',
        alignItems: 'center',
        marginHorizontal: 0,
        paddingVertical: 0,
    },
    overviewValue: {
        fontSize: 15,
        fontWeight: '800',
        color: colors.accent,
    },
    overviewLabel: {
        marginTop: 0,
        marginLeft: 3,
        fontSize: 10,
        color: colors.muted,
    },
    segment: {
        flexDirection: 'row',
        backgroundColor: colors.subtle,
        borderRadius: 10,
        padding: 2,
        marginBottom: 8,
    },
    segmentItem: {
        flex: 1,
        height: 28,
        borderRadius: 8,
        justifyContent: 'center',
        alignItems: 'center',
    },
    segmentItemActive: {
        backgroundColor: colors.card,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 2},
        shadowOpacity: 0.08,
        shadowRadius: 6,
        elevation: 2,
    },
    segmentText: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.muted,
    },
    segmentTextActive: {
        color: colors.accent,
    },
    noticeBox: {
        marginBottom: 6,
        paddingHorizontal: 9,
        paddingVertical: 5,
        borderRadius: 8,
        backgroundColor: colors.successBg,
        borderWidth: 1,
        borderColor: colors.successBorder,
    },
    noticeText: {
        fontSize: 11.5,
        color: colors.success,
    },
    errorBox: {
        marginBottom: 6,
        paddingHorizontal: 9,
        paddingVertical: 5,
        borderRadius: 8,
        backgroundColor: colors.dangerBg,
        borderWidth: 1,
        borderColor: colors.dangerBorder,
    },
    errorText: {
        fontSize: 11.5,
        color: colors.danger,
    },
    loadingBox: {
        paddingVertical: 24,
        alignItems: 'center',
    },
    loadingText: {
        marginTop: 6,
        fontSize: 12,
        color: colors.muted,
    },
    addButton: {
        height: 32,
        borderRadius: 9,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
        marginBottom: 8,
        shadowColor: colors.shadow,
        shadowOffset: {width: 0, height: 3},
        shadowOpacity: 0.2,
        shadowRadius: 6,
        elevation: 2,
    },
    addButtonText: {
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.onPrimary,
    },
    card: {
        backgroundColor: colors.card,
        borderRadius: 10,
        padding: 8,
        marginBottom: 6,
        borderWidth: 1,
        borderColor: colors.border,
    },
    cardHeader: {
        flexDirection: 'row',
        alignItems: 'flex-start',
        justifyContent: 'space-between',
    },
    cardTitle: {
        flex: 1,
        marginRight: 6,
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.text,
        lineHeight: 18,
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
    cardDesc: {
        marginTop: 3,
        fontSize: 11.5,
        color: colors.secondary,
        lineHeight: 15,
    },
    metaRow: {
        flexDirection: 'row',
        flexWrap: 'wrap',
        marginTop: 3,
    },
    periodTag: {
        fontSize: 12,
        fontWeight: '600',
        color: colors.accent,
        marginRight: 8,
    },
    periodButton: {height: 40},
    periodPreview: {backgroundColor: colors.tint, padding: 12, borderRadius: 10},
    datePair: {flexDirection: 'row', gap: 10},
    dateField: {flex: 1},
    metaTag: {
        marginRight: 6,
        marginTop: 0,
        fontSize: 10.5,
        color: colors.muted,
    },
    actionRow: {
        flexDirection: 'row',
        alignItems: 'center',
        marginTop: 5,
    },
    actionButton: {
        minWidth: 50,
        height: 26,
        paddingHorizontal: 8,
        borderRadius: 7,
        borderWidth: 1,
        borderColor: colors.accent,
        backgroundColor: colors.card,
        justifyContent: 'center',
        alignItems: 'center',
        marginLeft: 5,
    },
    actionButtonPrimary: {
        backgroundColor: colors.primary,
    },
    actionButtonDisabled: {
        opacity: 0.6,
    },
    actionText: {
        fontSize: 11.5,
        fontWeight: '600',
        color: colors.accent,
    },
    actionTextPrimary: {
        color: colors.onPrimary,
    },
    viewActionButton: {
        minWidth: 44,
        borderColor: colors.line,
    },
    viewActionText: {
        color: colors.secondary,
    },
    actionLead: {
        flex: 1,
    },
    expandInline: {
        alignSelf: 'flex-start',
        paddingVertical: 3,
    },
    expandInlineText: {
        fontSize: 11.5,
        fontWeight: '600',
        color: colors.accent,
    },
    projectCard: {
        flexDirection: 'row',
        alignItems: 'center',
        backgroundColor: colors.card,
        borderRadius: 10,
        paddingVertical: 7,
        paddingHorizontal: 9,
        marginBottom: 8,
        borderWidth: 1,
        borderColor: colors.border,
    },
    projectInfo: {
        flex: 1,
        marginRight: 8,
    },
    projectName: {
        fontSize: 14,
        fontWeight: '700',
        color: colors.text,
    },
    projectMeta: {
        marginTop: 2,
        fontSize: 10.5,
        color: colors.muted,
    },
    createTaskButton: {
        height: 28,
        paddingHorizontal: 10,
        borderRadius: 8,
        backgroundColor: colors.primary,
        justifyContent: 'center',
        alignItems: 'center',
    },
    createTaskButtonMuted: {
        opacity: 0.6,
    },
    createTaskButtonText: {
        fontSize: 12,
        fontWeight: '700',
        color: colors.onPrimary,
    },
    emptyBox: {
        marginTop: 4,
        paddingVertical: 22,
        paddingHorizontal: 14,
        borderRadius: 10,
        backgroundColor: colors.card,
        borderWidth: 1,
        borderColor: colors.border,
        alignItems: 'center',
    },
    emptyIcon: {
        fontSize: 22,
    },
    emptyTitle: {
        marginTop: 6,
        fontSize: 13.5,
        fontWeight: '700',
        color: colors.body,
    },
    emptyDesc: {
        marginTop: 3,
        fontSize: 11.5,
        color: colors.hint,
        textAlign: 'center',
        lineHeight: 16,
    },
    footerTip: {
        marginTop: 2,
        fontSize: 10.5,
        color: colors.hint,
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
        backgroundColor: colors.card,
        borderRadius: 18,
        padding: 20,
    },
    modalTitle: {
        fontSize: 17,
        fontWeight: '700',
        color: colors.text,
    },
    modalSubtitle: {
        marginTop: 4,
        fontSize: 12,
        color: colors.muted,
    },
    fieldLabel: {
        marginTop: 14,
        marginBottom: 6,
        fontSize: 12.5,
        fontWeight: '600',
        color: colors.body,
    },
    relationRow: {
        flexDirection: 'row',
    },
    relationChip: {
        flex: 1,
        height: 38,
        borderRadius: 10,
        borderWidth: 1.2,
        borderColor: colors.outline,
        backgroundColor: colors.field,
        justifyContent: 'center',
        alignItems: 'center',
        marginRight: 8,
    },
    relationChipActive: {
        borderColor: colors.accent,
        backgroundColor: colors.tint,
    },
    relationChipText: {
        fontSize: 12.5,
        fontWeight: '600',
        color: colors.secondary,
    },
    relationChipTextActive: {
        color: colors.accent,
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
        height: 76,
        paddingTop: 10,
        textAlignVertical: 'top',
    },
    detailHeader: {
        flexDirection: 'row',
        alignItems: 'flex-start',
        justifyContent: 'space-between',
    },
    detailLoadingRow: {
        flexDirection: 'row',
        alignItems: 'center',
        marginTop: 12,
    },
    detailLoadingText: {
        marginLeft: 8,
        fontSize: 12.5,
        color: colors.muted,
    },
    detailSectionTitle: {
        marginTop: 16,
        marginBottom: 8,
        fontSize: 12.5,
        fontWeight: '700',
        color: colors.body,
        letterSpacing: 0.5,
    },
    detailRow: {
        flexDirection: 'row',
        alignItems: 'flex-start',
        justifyContent: 'space-between',
        paddingVertical: 8,
        borderBottomWidth: 1,
        borderBottomColor: colors.subtle,
    },
    detailLabel: {
        width: 72,
        fontSize: 13,
        color: colors.muted,
    },
    detailValue: {
        flex: 1,
        fontSize: 13,
        fontWeight: '600',
        color: colors.text,
        textAlign: 'right',
        lineHeight: 19,
    },
    detailDesc: {
        padding: 12,
        borderRadius: 10,
        backgroundColor: colors.field,
        fontSize: 13,
        color: colors.secondary,
        lineHeight: 20,
    },
    detailEmpty: {
        fontSize: 12.5,
        color: colors.hint,
    },
    childRow: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        paddingVertical: 9,
        borderBottomWidth: 1,
        borderBottomColor: colors.subtle,
    },
    childName: {
        flex: 1,
        marginRight: 10,
        fontSize: 13,
        color: colors.body,
    },
    detailCloseButton: {
        height: 44,
        marginTop: 20,
        borderRadius: 11,
        backgroundColor: colors.subtle,
        justifyContent: 'center',
        alignItems: 'center',
    },
    detailCloseText: {
        fontSize: 14,
        fontWeight: '700',
        color: colors.secondary,
    },
});
