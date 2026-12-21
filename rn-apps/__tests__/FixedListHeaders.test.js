import React from 'react';
import {Modal, ScrollView, Text, TouchableOpacity} from 'react-native';
import {act, create} from 'react-test-renderer';
import TaskPage from '../app/components/task/TaskPage';
import AttendancePage from '../app/components/attendance/AttendancePage';
import FinancePage from '../app/components/finance/FinancePage';
import ChatPage from '../app/components/chat/ChatPage';
import {projectApi, todoApi} from '../app/api';

jest.mock('@react-native-community/geolocation', () => ({}));
jest.mock('react-native-safe-area-context', () => ({
    useSafeAreaInsets: () => ({top: 20, bottom: 12}),
}));
jest.mock('@react-navigation/native', () => ({useFocusEffect: jest.fn()}));
jest.mock('../app/utils/realtime', () => ({}));
jest.mock('../app/api', () => {
    const empty = async () => [];
    return {
        todoApi: {list: jest.fn()},
        projectApi: {current: jest.fn(async () => null), tasks: jest.fn(), staffOptions: empty},
        employeeApi: {attendancePage: empty, overtimePage: empty, tripPage: empty, leavePage: empty},
        propertyApi: {fundPage: empty, fundLogs: empty, categoryOptions: empty, assetTree: empty, assetLogs: empty},
    };
});

beforeEach(() => jest.clearAllMocks());

const labels = node => node.findAllByType(Text).map(t => t.props.children).flat();
const listOf = tree => tree.root.findAllByType(ScrollView).find(n => n.props.refreshControl);

test.each([
    [TaskPage, ['＋ 新建待办'], '新建待办', '创建'],
    [TaskPage, ['编辑'], '编辑待办', '保存'],
    [TaskPage, ['事务 ', '＋ 新建'], '新建事务', '创建'],
    [TaskPage, ['事务 ', '派生'], '派生事务', '确认派生'],
    [AttendancePage, ['＋ 发起申请'], '发起申请', '提交申请'],
    [FinancePage, ['资产 ', '＋ 新建资产'], '新建资产', '创建资产'],
    [FinancePage, ['＋ 新建账户'], '新建账户', '创建账户'],
])('%p %j 使用底部抽屉，标题和操作区保持固定', async (Page, entries, title, submit) => {
    if (Page === TaskPage) {
        todoApi.list.mockResolvedValueOnce([{id: 1, title: '测试待办', status: 'CREATED'}]);
        projectApi.current.mockResolvedValueOnce({id: 2, name: '测试项目', status: 'ACTIVE'});
        projectApi.tasks.mockResolvedValueOnce([{id: 3, name: '父事务', status: 'TODO'}]);
    }
    let tree;
    await act(async () => { tree = create(<Page />); });
    try {
        for (const entry of entries) {
            const button = tree.root.findAllByType(TouchableOpacity)
                .find(node => labels(node).includes(entry));
            await act(async () => button.props.onPress());
        }
        const drawer = tree.root.findAllByType(Modal).find(node => node.props.visible);
        expect(drawer.props.animationType).toBe('slide');
        expect(labels(drawer)).toEqual(expect.arrayContaining([title, submit, '取消']));
        const body = labels(drawer.findByType(ScrollView));
        expect(body).not.toContain(title);
        expect(body).not.toContain(submit);
        await act(async () => drawer.props.onRequestClose());
        expect(drawer.props.visible).toBe(false);
    } finally {
        await act(async () => tree.unmount());
    }
});

test('记账抽屉从底部滑入，表单滚动时标题和保存按钮保持固定', async () => {
    let tree;
    await act(async () => { tree = create(<FinancePage />); });
    try {
        const entry = tree.root.findAllByType(TouchableOpacity)
            .find(button => labels(button).includes('记账'));
        await act(async () => entry.props.onPress());
        const drawer = tree.root.findByType(Modal);
        expect(drawer.props.animationType).toBe('slide');
        expect(labels(drawer)).toEqual(expect.arrayContaining(['资金记账', '保存记账']));
        const body = drawer.findByType(ScrollView);
        expect(labels(body)).toContain('金额（元）');
        expect(labels(body)).not.toContain('保存记账');
        expect(labels(body)).not.toContain('资金记账');
        await act(async () => drawer.props.onRequestClose());
        expect(drawer.props.visible).toBe(false);
    } finally {
        await act(async () => tree.unmount());
    }
});

test.each([
    [FinancePage, '资金余额合计（元）', '＋ 新建账户'],
    [AttendancePage, '我的记录概览', '＋ 发起申请'],
    [ChatPage, '系统通知', '系'],
])('%p 顶部信息与操作独立于下拉刷新列表', async (Page, label, action) => {
    let tree;
    await act(async () => { tree = create(<Page />); });
    try {
        const list = listOf(tree);
        expect(list.props.refreshControl.props.onRefresh).toEqual(expect.any(Function));
        for (const text of [label, action]) {
            expect(labels(tree.root)).toContain(text);
            expect(labels(list)).not.toContain(text);
        }
    } finally {
        await act(async () => tree.unmount());
    }
});

test('长待办列表保留下拉刷新，切换事务后新建按钮仍固定', async () => {
    todoApi.list.mockResolvedValue(Array.from({length: 35}, (_, id) => ({
        id, title: `事项${id}`, status: 'CREATED',
    })));
    let tree;
    await act(async () => { tree = create(<TaskPage />); });
    try {
        const list = listOf(tree);
        expect(labels(list)).toContain('事项34');
        expect(labels(list)).not.toContain('待办总数');
        expect(labels(list)).not.toContain('＋ 新建待办');
        await act(async () => list.props.refreshControl.props.onRefresh());
        expect(todoApi.list).toHaveBeenCalledTimes(2);
        const tab = tree.root.findAllByType(TouchableOpacity)
            .find(button => labels(button).includes('事务 '));
        await act(async () => tab.props.onPress());
        expect(listOf(tree)).not.toBe(list);
        expect(labels(tree.root)).toContain('＋ 新建');
        expect(labels(listOf(tree))).not.toContain('＋ 新建');
    } finally {
        await act(async () => tree.unmount());
    }
});
