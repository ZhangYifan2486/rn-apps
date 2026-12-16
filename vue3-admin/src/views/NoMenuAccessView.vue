<template>
  <section class="page-section">
    <div class="empty-menu-card">
      <span class="eyebrow">NO MENU ASSIGNED</span>
      <h1>当前角色尚未配置可见菜单</h1>
      <p>请联系管理员确认职员资料已关联正确的系统角色，并在角色管理中为该角色启用菜单权限。</p>
    </div>
  </section>
</template>

<style scoped>
.page-section { display: grid; min-height: 55vh; place-items: center; }
.empty-menu-card { max-width: 520px; padding: 48px; border: 1px solid #e8edf5; border-radius: 20px; background: #fff; text-align: center; }
.eyebrow { color: #4b5fc0; font-size: 11px; font-weight: 700; letter-spacing: .14em; }
h1 { margin: 14px 0 8px; color: #17243b; font-size: 22px; }
p { margin: 0; color: #5c6675; font-size: 14px; line-height: 1.7; }
</style>
