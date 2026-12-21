export function menuPath(node) {
  // 旧菜单中工作台和后台管理目录都使用 /，只修正工作台。
  if (node.routeName === 'dashboard' && node.path === '/') return '/dashboard'
  if (!node.path) return ''
  return node.path.startsWith('/') ? node.path : `/${node.path}`
}

export function menuPaths(nodes) {
  return nodes.flatMap((node) => {
    const path = menuPath(node)
    return [...(path ? [path] : []), ...menuPaths(node.children || [])]
  })
}

export function firstMenuPath(nodes) {
  for (const node of nodes) {
    const path = firstMenuPath(node.children || []) || menuPath(node)
    if (path) return path
  }
  return null
}
