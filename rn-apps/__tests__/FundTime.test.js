import React from 'react';
import {Text, TextInput, TouchableOpacity} from 'react-native';
import {act, create} from 'react-test-renderer';
import FinancePage from '../app/components/finance/FinancePage';
import DateTimeField from '../app/components/common/DateTimeField';
import {propertyApi} from '../app/api';

jest.mock('react-native-safe-area-context', () => ({
    useSafeAreaInsets: () => ({top: 20, bottom: 12}),
}));
jest.mock('../app/api', () => {
    const empty = async () => [];
    return {propertyApi: {
        fundPage: async () => ({records: [{id: 7, name: '测试账户', status: 'ACTIVE', balance: 30}]}),
        categoryOptions: async () => [{id: 3, name: '餐饮'}, {id: 4, name: '自定义分类'}],
        fundLogs: empty, assetTree: empty, assetLogs: empty,
        transactFund: jest.fn(),
    }};
});

test.each([
    ['增加', 'INCREASE', 'default', null],
    ['扣减', 'DECREASE', 'custom', '2024-02-29T00:05:00'],
    ['增加', 'INCREASE', 'custom', '2024-02-29T00:05:00'],
    ['扣减', 'DECREASE', 'reset', null],
])('%s 记账时间 %s %s', async (label, action, mode, occurredAt) => {
    let tree;
    await act(async () => { tree = create(<FinancePage />); });
    const press = async text => {
        const button = tree.root.findAllByType(TouchableOpacity)
            .find(node => node.findAllByType(Text).some(t => t.props.children === text));
        await act(async () => button.props.onPress());
    };
    const field = name => tree.root.findAllByType(DateTimeField).find(f => f.props.label === name);
    try {
        await press('记账');
        await press(label);
        const selected = name => tree.root.findByProps({accessibilityLabel: name}).props.accessibilityState.checked;
        expect(selected('不指定')).toBe(true);
        await press('餐饮');
        expect(selected('餐饮')).toBe(true);
        await press('自定义分类');
        expect(selected('餐饮')).toBe(false);
        expect(selected('自定义分类')).toBe(true);
        if (mode !== 'custom') await press('不指定');
        const amount = tree.root.findAllByType(TextInput).find(t => t.props.placeholder === '0.00');
        await act(async () => amount.props.onChangeText('12.34'));
        if (mode !== 'default') {
            await act(async () => field('记账日期').props.onChange('2024-02-29'));
            expect(field('记账时间').props.value).toMatch(/^\d\d:\d\d$/);
            await act(async () => field('记账时间').props.onChange('00:05'));
            if (mode === 'reset') await press('恢复默认');
        }
        await press('保存记账');
        expect(propertyApi.transactFund).toHaveBeenLastCalledWith(7, {
            action, amount: 12.34, occurredAt, ...(mode === 'custom' ? {categoryId: 4} : {}),
        });
        await press('记账');
        expect(selected('不指定')).toBe(true);
        expect(field('记账日期').props.value).toBe('');
        expect(field('记账时间').props.value).toBe('');
    } finally {
        await act(async () => tree.unmount());
    }
});
