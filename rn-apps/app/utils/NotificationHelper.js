import { Platform } from 'react-native';
import PushNotification from 'react-native-push-notification';

// iOS 需先初始化并申请通知权限（Android 仍走下方 createChannel，不受影响）
if (Platform.OS === 'ios') {
  PushNotification.configure({
    requestPermissions: true,
  });
}

// 创建通知渠道（Android 8.0+ 必需）
PushNotification.createChannel(
  {
    channelId: 'default-channel',
    channelName: '默认通知',
    channelDescription: '应用默认通知渠道',
    playSound: true,
    soundName: 'default',
    importance: 4, // IMPORTANCE_HIGH
    vibrate: true,
  },
  (created) => console.log('通知渠道创建' + (created ? '成功' : '失败')),
);

export const sendLocalNotification = (title, message, options = {}) => {
  PushNotification.localNotification({
    channelId: 'default-channel',
    title: title || '通知',
    message: message || '',
    playSound: true,
    soundName: 'default',
    vibrate: true,
    largeIcon: 'ic_launcher',
    smallIcon: 'ic_notification',
    bigText: message,
    subText: options.subText || '',
    ...options,
  });
};

export const scheduleNotification = (title, message, date, options = {}) => {
  PushNotification.localNotificationSchedule({
    channelId: 'default-channel',
    title: title || '通知',
    message: message || '',
    date,
    allowWhileIdle: true,
    playSound: true,
    soundName: 'default',
    vibrate: true,
    largeIcon: 'ic_launcher',
    smallIcon: 'ic_notification',
    bigText: message,
    ...options,
  });
};

export default PushNotification;
