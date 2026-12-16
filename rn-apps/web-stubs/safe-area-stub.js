import React, { createContext, useContext } from 'react';
import { View } from 'react-native-web';

const INITIAL_INSETS = { top: 0, right: 0, bottom: 0, left: 0 };
const INITIAL_FRAME = { x: 0, y: 0, width: 390, height: 844 };

export const SafeAreaInsetsContext = createContext(INITIAL_INSETS);
export const SafeAreaFrameContext = createContext(INITIAL_FRAME);
export const SafeAreaContext = SafeAreaInsetsContext;

export function SafeAreaProvider({ children, style, initialMetrics }) {
  const insets = initialMetrics?.insets || INITIAL_INSETS;
  const frame = initialMetrics?.frame || INITIAL_FRAME;
  return (
    <SafeAreaFrameContext.Provider value={frame}>
      <SafeAreaInsetsContext.Provider value={insets}>
        <View style={[{ flex: 1 }, style]}>{children}</View>
      </SafeAreaInsetsContext.Provider>
    </SafeAreaFrameContext.Provider>
  );
}

export function SafeAreaView({ children, style, ...rest }) {
  return (
    <View style={[{ flex: 1 }, style]} {...rest}>
      {children}
    </View>
  );
}

export function useSafeAreaInsets() {
  return useContext(SafeAreaInsetsContext) || INITIAL_INSETS;
}

export function useSafeAreaFrame() {
  return useContext(SafeAreaFrameContext) || INITIAL_FRAME;
}

export const initialWindowMetrics = {
  insets: INITIAL_INSETS,
  frame: INITIAL_FRAME,
};
