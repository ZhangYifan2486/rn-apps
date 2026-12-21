import React, {createContext, useContext, useMemo, useState} from 'react';
import {storage} from './storage';

const THEME_KEY = 'app_theme';

const blue = {
  background: '#f4f6fb', card: '#ffffff', field: '#f8fafc', subtle: '#f1f5f9',
  border: '#e9ecf3', outline: '#dbe2ee', line: '#cbd5e1',
  text: '#0f172a', body: '#334155', secondary: '#475569', muted: '#64748b', hint: '#94a3b8',
  primary: '#4f6ef7', onPrimary: '#ffffff', onPrimaryMuted: '#edf0ff',
  accent: '#405ce0', tint: '#eef2ff', accentBorder: '#c7d2fe',
  header: '#24292e', headerLink: '#93c5fd', splash: '#0f172a',
  success: '#047857', successBg: '#ecfdf5', successBorder: '#a7f3d0',
  danger: '#b91c1c', dangerBg: '#fef2f2', dangerBorder: '#fecaca',
  warning: '#b45309', warningBg: '#fff7ed',
  cyan: '#0e7490', cyanBg: '#ecfeff', purple: '#7c3aed', purpleBg: '#f5f3ff',
  shadow: '#0f172a',
};

const themes = {
  blue,
  yellow: {
    ...blue, background: '#faf7ef', field: '#fffbef', subtle: '#f7f3e8',
    border: '#ebe5d7', outline: '#ded6c4', text: '#282113',
    primary: '#facc32', onPrimary: '#302304', onPrimaryMuted: '#5b450a',
    accent: '#865500', tint: '#fff4c2', accentBorder: '#edcd63',
    header: '#322912', headerLink: '#ffdf73', splash: '#241d0b',
  },
  green: {
    ...blue, background: '#f0f7f4', field: '#f6fbf8', subtle: '#eaf3ee',
    border: '#dcebe3', outline: '#cadfd5', text: '#112b23',
    primary: '#087a54', onPrimaryMuted: '#daf9eb', accent: '#066b49',
    tint: '#dcf7e9', accentBorder: '#9ddcc0',
    header: '#12382e', headerLink: '#92ebc6', splash: '#09261e',
  },
  black: {
    background: '#080809', card: '#1a1a1c', field: '#242427', subtle: '#2b2b2f',
    border: '#323236', outline: '#444449', line: '#636369',
    text: '#fafafa', body: '#e4e4e7', secondary: '#d4d4d8', muted: '#b5b5bd', hint: '#9898a1',
    primary: '#ededf0', onPrimary: '#111113', onPrimaryMuted: '#424247',
    accent: '#fafafa', tint: '#343439', accentBorder: '#72727a',
    header: '#101012', headerLink: '#e4e4e7', splash: '#080809',
    success: '#6ee7b7', successBg: '#11362c', successBorder: '#23614f',
    danger: '#fca5a5', dangerBg: '#421f25', dangerBorder: '#71343c',
    warning: '#fcd378', warningBg: '#422f13',
    cyan: '#7dd3fc', cyanBg: '#123443', purple: '#c4b5fd', purpleBg: '#32264b',
    shadow: '#000000',
  },
};

export const palettes = Object.fromEntries(Object.entries(themes).map(([name, colors]) => [
  name,
  {
    ...colors,
    banner: name === 'black' ? colors.subtle : colors.primary,
    bannerText: name === 'black' ? colors.text : colors.onPrimary,
    bannerMuted: name === 'black' ? colors.body : colors.onPrimaryMuted,
  },
]));

const validTheme = name => Object.prototype.hasOwnProperty.call(palettes, name);
export const ThemeContext = createContext({
  theme: 'blue', colors: blue, isDark: false, setTheme: () => {},
});

export const useAppTheme = () => useContext(ThemeContext);

export function useThemeStyles(createStyles) {
  const theme = useAppTheme();
  const styles = useMemo(() => createStyles(theme.colors), [createStyles, theme.colors]);
  return {...theme, styles};
}

export default function ThemeProvider({children}) {
  const [theme, select] = useState(() => {
    const saved = storage.getString(THEME_KEY);
    return validTheme(saved) ? saved : 'blue';
  });
  const value = useMemo(() => ({
    theme, colors: palettes[theme], isDark: theme === 'black',
    setTheme(name) {
      if (!validTheme(name) || name === theme) return;
      storage.set(THEME_KEY, name);
      select(name);
    },
  }), [theme]);
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}
