import React from 'react';
import { View } from 'react-native-web';

export function enableScreens() {}
export function screensEnabled() {
  return true;
}

export const ScreenContainer = React.forwardRef(({ style, children, enabled, ...rest }, ref) => (
  <View ref={ref} style={[{ flex: 1 }, style]} {...rest}>
    {children}
  </View>
));

export const Screen = React.forwardRef(
  ({ style, children, active, activityState, enabled, ...rest }, ref) => {
    const hidden = activityState === 0 || active === 0;
    return (
      <View
        ref={ref}
        style={[style, { flex: 1, display: hidden ? 'none' : 'flex' }]}
        {...rest}
      >
        {children}
      </View>
    );
  },
);

export const NativeScreen = Screen;
export const NativeScreenContainer = ScreenContainer;
export const ScreenStack = ScreenContainer;
export const ScreenStackHeaderConfig = () => null;
