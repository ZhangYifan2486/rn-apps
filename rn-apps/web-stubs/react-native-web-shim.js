export * from 'react-native-web';

export const InteractionManager = {
  runAfterInteractions(task) {
    const id = setTimeout(() => {
      if (typeof task === 'function') task();
      else if (task && typeof task.gen === 'function') task.gen();
    }, 0);
    return { cancel: () => clearTimeout(id) };
  },
  createInteractionHandle: () => 0,
  clearInteractionHandle: () => {},
  setDeadline: () => {},
};

export const TurboModuleRegistry = {
  get: () => null,
  getEnforcing: () => ({}),
};
