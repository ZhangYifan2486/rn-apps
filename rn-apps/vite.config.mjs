import { defineConfig, transformWithOxc } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const stubFile = path.resolve(__dirname, 'web-stubs/native-stubs.js');

const jsAsTsxPlugin = {
  name: 'js-as-tsx',
  enforce: 'pre',
  async transform(code, id) {
    if (!id.includes('node_modules') && id.endsWith('.js')) {
      return transformWithOxc(code, id.replace(/\.js$/, '.tsx'), {
        lang: 'tsx',
        jsx: { runtime: 'automatic' },
      });
    }
  },
};

export default defineConfig({
  plugins: [
    jsAsTsxPlugin,
    react({
      include: /\.(js|jsx|ts|tsx)$/,
    }),
  ],
  define: {
    __DEV__: JSON.stringify(process.env.NODE_ENV !== 'production'),
    global: 'window',
    'process.env': {},
  },
  resolve: {
    extensions: ['.web.tsx', '.web.ts', '.web.jsx', '.web.js', '.tsx', '.ts', '.jsx', '.js', '.json'],
    alias: [
      { find: /^react-native$/, replacement: path.resolve(__dirname, 'web-stubs/react-native-web-shim.js') },
      { find: /^react-native\/Libraries\/.+/, replacement: stubFile },
      { find: 'react-native-safe-area-context', replacement: path.resolve(__dirname, 'web-stubs/safe-area-stub.js') },
      { find: 'react-native-screens', replacement: path.resolve(__dirname, 'web-stubs/screens-stub.js') },
      { find: 'react-native-mmkv', replacement: stubFile },
      { find: 'rn-fetch-blob', replacement: stubFile },
      { find: 'react-native-permissions', replacement: stubFile },
      { find: 'react-native-push-notification', replacement: stubFile },
      { find: '@react-native-camera-roll/camera-roll', replacement: stubFile },
      { find: 'react-native-i18n', replacement: stubFile },
    ],
  },
  optimizeDeps: {
    rolldownOptions: {
      moduleTypes: {
        '.js': 'tsx',
      },
    },
  },
  server: {
    host: '0.0.0.0',
    port: 5174,
    open: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        ws: true,
      },
    },
  },
});
