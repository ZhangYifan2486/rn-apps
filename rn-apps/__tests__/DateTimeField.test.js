import React from 'react';
import {Platform} from 'react-native';
import {act, create} from 'react-test-renderer';
import {DateTimePickerAndroid} from '@react-native-community/datetimepicker';
import DateTimeField from '../app/components/common/DateTimeField';

const os = Platform.OS;
afterEach(() => {
    Platform.OS = os;
    jest.clearAllMocks();
});

test.each([
    ['date', '2028-02-29', '2028-03-01'],
    ['time', '09:01', '00:05'],
])('Android %s 取消不改值，确定后回填本地日期或时间', async (mode, value, expected) => {
    Platform.OS = 'android';
    const onChange = jest.fn();
    let tree;
    await act(async () => {
        tree = create(<DateTimeField label="开始" mode={mode} value={value} clearable onChange={onChange} />);
    });
    try {
        await act(async () => tree.root.findByProps({accessibilityLabel: '选择开始'}).props.onPress());
        const picker = DateTimePickerAndroid.open.mock.calls[0][0];
        expect(picker.mode).toBe(mode);
        const chosen = new Date(2028, 2, 1, 0, 5);
        await act(async () => picker.onChange({type: 'dismissed'}, chosen));
        expect(onChange).not.toHaveBeenCalled();
        await act(async () => picker.onChange({type: 'set'}, chosen));
        expect(onChange).toHaveBeenCalledWith(expected);
        await act(async () => tree.root.findByProps({accessibilityLabel: '清空开始'}).props.onPress());
        expect(onChange).toHaveBeenLastCalledWith('');
    } finally {
        await act(async () => tree.unmount());
    }
});
