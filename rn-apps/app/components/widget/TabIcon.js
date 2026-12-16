/** 底部导航：SVG 图标 + 文字标签，五栏统一尺寸、间距与配色 */
import React from 'react';
import PropTypes from 'prop-types';
import {StyleSheet, Text, View} from 'react-native';
import {TAB_ICONS} from './TabIcons';

const propTypes = {
    focused: PropTypes.bool,
    title: PropTypes.string,
    color: PropTypes.string,
};

const ACTIVE_COLOR = '#3B82F6';
const INACTIVE_COLOR = '#8A94A6';

function TabIcon({focused, title, color}) {
    const Icon = TAB_ICONS[title];
    const textColor = focused ? ACTIVE_COLOR : INACTIVE_COLOR;
    return (
        <View style={styles.wrap}>
            {Icon ? <Icon focused={focused} color={color} /> : null}
            <Text
                numberOfLines={1}
                style={[
                    styles.label,
                    {color: textColor},
                    focused && styles.labelFocused,
                ]}
            >
                {title}
            </Text>
        </View>
    );
}

TabIcon.propTypes = propTypes;

const styles = StyleSheet.create({
    wrap: {
        minWidth: 52,
        alignItems: 'center',
        justifyContent: 'center',
        paddingVertical: 2,
    },
    label: {
        marginTop: 2,
        fontSize: 11,
        lineHeight: 14,
        fontWeight: '500',
        letterSpacing: 0.3,
    },
    labelFocused: {
        fontWeight: '700',
    },
});

export default TabIcon;
