module.exports = {
  preset: 'react-native',
  transformIgnorePatterns: [
    'node_modules/(?!((jest-)?react-native[^/]*|@react-native(-community)?|@react-navigation|react-redux|@bottom-tabs|color(?:-convert|-name|-string)?|@react-native-masked-view|use-latest-callback|use-sync-external-store)/)',
  ],
  setupFilesAfterEnv: ['react-native-gesture-handler/jestSetup.js'],
};
