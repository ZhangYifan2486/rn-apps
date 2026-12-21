/**
 * 通讯录页
 */
import {useThemeStyles} from '../../utils/ThemeContext';
import React from 'react';
import {StyleSheet, View} from 'react-native';

export default function ContactsPage() {
    const {styles} = useThemeStyles(createStyles);
    return <View style={styles.container} />;
}

const createStyles = colors => StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: colors.card,
    },
});
