/**
 * 底部导航 SVG 图标（事务 / 考勤 / 财账 / 聊天 / 我的）
 * 统一尺寸 24 视图、1.8 描边、圆头圆角；选中态呈现原始双色（主描边 + 主题强调），
 * 未选中态统一为灰蓝色，保证图标与文字风格一致。
 */
import React from 'react';
import Svg, {Circle, Path, Rect} from 'react-native-svg';

import {useAppTheme} from '../../utils/ThemeContext';

const strokeProps = {
    strokeWidth: 1.8,
    strokeLinecap: 'round',
    strokeLinejoin: 'round',
};

function SvgBase({children}) {
    return (
        <Svg width={22} height={22} viewBox="0 0 24 24" fill="none">
            {children}
        </Svg>
    );
}

function TaskTabIcon({focused, color: accent}) {
    const {colors} = useAppTheme();
    const main = focused ? colors.text : accent;
    return (
        <SvgBase>
            <Rect
                x="3.5"
                y="3.5"
                width="17"
                height="17"
                rx="3.5"
                stroke={main}
                {...strokeProps}
            />
            <Path d="M7.5 9.5L9 11L11.5 8.5" stroke={accent} {...strokeProps} />
            <Path d="M14 9.8H16.5" stroke={main} {...strokeProps} />
            <Path d="M7.5 14.8H16.5" stroke={main} {...strokeProps} />
        </SvgBase>
    );
}

function AttendanceTabIcon({focused, color: accent}) {
    const {colors} = useAppTheme();
    const main = focused ? colors.text : accent;
    return (
        <SvgBase>
            <Rect
                x="3.5"
                y="4.5"
                width="17"
                height="16"
                rx="3.5"
                stroke={main}
                {...strokeProps}
            />
            <Path d="M8 3V6" stroke={main} {...strokeProps} />
            <Path d="M16 3V6" stroke={main} {...strokeProps} />
            <Path d="M3.5 9.5H20.5" stroke={main} {...strokeProps} />
            <Path d="M9.5 14.8L11.2 16.5L14.8 13" stroke={accent} {...strokeProps} />
        </SvgBase>
    );
}

function FinanceTabIcon({focused, color: accent}) {
    const {colors} = useAppTheme();
    const main = focused ? colors.text : accent;
    return (
        <SvgBase>
            <Rect
                x="3.5"
                y="3.5"
                width="17"
                height="17"
                rx="3.5"
                stroke={main}
                {...strokeProps}
            />
            <Path d="M9.5 7.5L12 11L14.5 7.5" stroke={accent} {...strokeProps} />
            <Path d="M12 11V16.5" stroke={accent} {...strokeProps} />
            <Path d="M9.2 11.8H14.8" stroke={accent} {...strokeProps} />
            <Path d="M9.2 14.3H14.8" stroke={accent} {...strokeProps} />
        </SvgBase>
    );
}

function ChatTabIcon({focused, color: accent}) {
    const {colors} = useAppTheme();
    const main = focused ? colors.text : accent;
    return (
        <SvgBase>
            <Path
                d="M7 3.5H17C18.933 3.5 20.5 5.067 20.5 7V15C20.5 16.933 18.933 18.5 17 18.5H8.5L4.5 20.5C3.9 20.8 3.5 20.35 3.5 19.7V7C3.5 5.067 5.067 3.5 7 3.5Z"
                stroke={main}
                {...strokeProps}
            />
            <Path d="M8 9.8H16" stroke={accent} {...strokeProps} />
            <Path d="M8 13.5H13" stroke={accent} {...strokeProps} />
        </SvgBase>
    );
}

function MyTabIcon({focused, color: accent}) {
    const {colors} = useAppTheme();
    const main = focused ? colors.text : accent;
    return (
        <SvgBase>
            <Rect
                x="3.5"
                y="3.5"
                width="17"
                height="17"
                rx="3.5"
                stroke={main}
                {...strokeProps}
            />
            <Circle cx="12" cy="9.5" r="2.5" stroke={accent} {...strokeProps} />
            <Path
                d="M7.5 17C7.5 14.8 9.5 13.5 12 13.5C14.5 13.5 16.5 14.8 16.5 17"
                stroke={accent}
                {...strokeProps}
            />
        </SvgBase>
    );
}

export const TAB_ICONS = {
    事务: TaskTabIcon,
    考勤: AttendanceTabIcon,
    财账: FinanceTabIcon,
    聊天: ChatTabIcon,
    我的: MyTabIcon,
};

export default TAB_ICONS;
