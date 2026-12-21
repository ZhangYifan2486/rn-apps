import React from 'react';
import {Text, TouchableOpacity} from 'react-native';
import {act, create} from 'react-test-renderer';
import TaskPage from '../app/components/task/TaskPage';
import {periodRange, todoPayload, todayText} from '../app/components/task/todoPeriod';
import {todoApi} from '../app/api';

jest.mock('react-native-safe-area-context', () => ({
    useSafeAreaInsets: () => ({top: 20, bottom: 12}),
}));

jest.mock('../app/api', () => ({
    projectApi: {current: async () => null, staffOptions: async () => []},
    todoApi: {list: jest.fn(), create: jest.fn(), update: jest.fn()},
}));

test('weekly and monthly ranges follow calendar boundaries', () => {
    expect(periodRange('WEEKLY', '2027-01-03')).toEqual(['2026-12-28', '2027-01-03']);
    expect(periodRange('WEEKLY', '2027-01-04')).toEqual(['2027-01-04', '2027-01-10']);
    expect(periodRange('MONTHLY', '2028-02-10')).toEqual(['2028-02-01', '2028-02-29']);
});

test('one-time dates can be empty but must be valid and ordered', () => {
    const form = {title: '事项', description: '', category: '', repeatType: 'ONCE', startDate: '', endDate: ''};
    expect(todoPayload(form)).toMatchObject({startDate: null, endDate: null});
    expect(() => todoPayload({...form, endDate: '2026-02-29'})).toThrow('有效日期');
    expect(() => todoPayload({...form, startDate: '2026-03-02', endDate: '2026-03-01'})).toThrow('早于');
});

test('create weekly, edit monthly and retain the attachment and task', async () => {
    todoApi.list.mockResolvedValue([]);
    todoApi.create.mockImplementation(async payload => ({
        ...payload, id: 8, taskId: 3, imageUrl: '/public/test.png', status: 'CREATED',
    }));
    todoApi.update.mockImplementation(async (id, payload) => ({...payload, id, status: 'CREATED'}));
    let tree;
    await act(async () => { tree = create(<TaskPage />); });
    const press = async label => {
        const button = tree.root.findAllByType(TouchableOpacity).find(node =>
            node.findAllByType(Text).some(text => text.props.children === label),
        );
        await act(async () => button.props.onPress());
    };
    try {
        await press('＋ 新建待办');
        expect(tree.root.findByProps({accessibilityLabel: '选择开始日期'})).toBeTruthy();
        expect(tree.root.findByProps({accessibilityLabel: '选择结束日期'})).toBeTruthy();
        await act(async () => tree.root.findByProps({placeholder: '请输入待办标题'}).props.onChangeText('周报'));
        await press('每周待办');
        expect(tree.root.findAllByProps({accessibilityLabel: '选择开始日期'})).toHaveLength(0);
        await press('创建');
        const [startDate, endDate] = periodRange('WEEKLY', todayText());
        expect(todoApi.create).toHaveBeenCalledWith(expect.objectContaining({repeatType: 'WEEKLY', startDate, endDate}));
        await press('编辑');
        await press('每月待办');
        await press('保存');
        expect(todoApi.update).toHaveBeenCalledWith(8, expect.objectContaining({
            repeatType: 'MONTHLY', taskId: 3, imageUrl: '/public/test.png', title: '周报',
        }));
        expect(todoApi.update.mock.calls[0][1]).not.toHaveProperty('status');
    } finally {
        await act(async () => tree.unmount());
    }
});
