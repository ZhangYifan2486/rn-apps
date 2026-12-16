import React, { createContext, Component } from 'react';

export const ThemeContext = createContext({
  isDark: false,
  toggleTheme: () => {},
  colors: {},
});

export const lightColors = {
  background: '#f5f5f5',
  card: '#ffffff',
  text: '#333333',
  textSecondary: '#666666',
  textTertiary: '#999999',
  border: '#e0e0e0',
  primary: '#007AFF',
  headerBg: '#24292e',
  headerText: '#efefef',
  tabBarBg: '#ffffff',
  tabBarBorder: '#e0e0e0',
};

export const darkColors = {
  background: '#121212',
  card: '#1e1e1e',
  text: '#e0e0e0',
  textSecondary: '#aaaaaa',
  textTertiary: '#777777',
  border: '#333333',
  primary: '#0a84ff',
  headerBg: '#1a1a1a',
  headerText: '#e0e0e0',
  tabBarBg: '#1a1a1a',
  tabBarBorder: '#333333',
};

export default class ThemeProvider extends Component {
  constructor(props) {
    super(props);
    this.state = {
      isDark: false,
    };
  }

  toggleTheme = () => {
    this.setState(prev => ({ isDark: !prev.isDark }));
  };

  render() {
    const { isDark } = this.state;
    const colors = isDark ? darkColors : lightColors;
    return (
      <ThemeContext.Provider value={{ isDark, toggleTheme: this.toggleTheme, colors }}>
        {this.props.children}
      </ThemeContext.Provider>
    );
  }
}
