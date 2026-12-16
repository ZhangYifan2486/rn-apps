/**
 * @format
 */

import 'react-native-gesture-handler';
import { AppRegistry } from 'react-native';
import App from './App';
import { name as appName } from './app.json';
import { enableScreens } from 'react-native-screens';

// 初始化screens
enableScreens();
AppRegistry.registerComponent(appName, () => App);
