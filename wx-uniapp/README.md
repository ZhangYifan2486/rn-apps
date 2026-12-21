# 厂区访客通行 · 访客微信小程序（wx-uniapp）

厂区访客NFC智能终端系统 —— **访客端**。访客通过本小程序提交来访申请、填写来访事务、查看审批进度。
按需求约定：**本端不包含蓝牙 / NFC 硬件操作**，刷卡由 NFC 访客卡在厂区完成，硬件交互仅由员工 RN APP 负责。

## 技术选型

| 项 | 选择 | 说明 |
| --- | --- | --- |
| 框架 | uni-app（Vue3 + Vite） | 官方 `dcloudio/uni-preset-vue#vite` 模板 |
| uni-app 版本 | `3.0.0-5020420260813003` | 当前**最新正式稳定版**（HBuilderX 5.02 正式版线，2026-08-13），非 alpha |
| Vue | `^3.4.21` | Composition API + `<script setup>` |
| 构建 | Vite `5.2.8` | uni-app 官方锁定版本 |
| 样式 | SCSS | 全局 `src/uni.scss`，页面使用 `lang="scss"` |
| 目标平台 | `mp-weixin`（主）/ `h5`（调试） | 兼容微信基础库 2.30+ |

> 版本策略：只使用 `@dcloudio/*` 的**正式版**（形如 `3.0.0-<版本><日期><序号>`，不含 `alpha`），
> 所有 `@dcloudio/*` 包版本保持完全一致，避免运行时与编译器版本错配。

## 环境要求

- Node.js >= 18（推荐 20.x）
- 微信开发者工具（稳定版）
- 微信小程序 AppID（测试可用测试号）

## 快速开始

```bash
# 1. 安装依赖
npm install

# 2. 开发调试（编译到微信小程序）
npm run dev:mp-weixin
```

编译成功后，用**微信开发者工具**导入目录：`dist/dev/mp-weixin`（该命令是 watch 模式，改代码会自动重新编译）。

也可用浏览器调试 H5 版本：`npm run dev:h5`。

> 构建过程输出的 `DEPRECATION WARNING [legacy-js-api]` 来自 Vite 5 内置的 Sass 调用方式，
> uni-app 已锁定 Vite 5.2.8，属于上游已知提示，**不影响编译与运行结果**。

### 打包

```bash
npm run build:mp-weixin
```

产物目录：`dist/build/mp-weixin`，用微信开发者工具打开该目录后上传审核发布。

> tabBar 当前采用纯文字方案（微信支持不带图标），如需图标，将 png 放入 `src/static/tabbar/`，
> 并在 `src/pages.json` 的 `tabBar.list` 中补充 `iconPath` / `selectedIconPath` 即可。

### 必须配置的两处

1. **AppID**：`src/manifest.json` → `mp-weixin.appid` 填入微信公众平台申请到的 AppID。
2. **接口地址**：
   - 开发：`.env.development` → `VITE_API_BASE_URL`（真机预览请填电脑局域网 IP，不能用 `localhost`）
   - 生产：`.env.production` → `VITE_API_BASE_URL`（必须是已备案并在微信后台配置的 https 合法域名）

开发阶段微信开发者工具需勾选：**详情 → 本地设置 → 不校验合法域名**。

## 目录结构

```
src/
├── api/                 # 接口层：按业务模块拆分，页面只调用这里
│   ├── index.js         # 统一出口
│   ├── visitor.js       # 访客申请相关接口（对接 Java 后端）
│   ├── user.js          # 微信一键登录、访客信息
│   ├── car.js           # 访客车牌登记
│   └── common.js        # 员工/部门/帮助等公共接口
├── components/          # 公共组件（easycom 自动引入）
│   └── vi-status-tag/   # 申请状态标签
├── config/
│   └── index.js         # 环境变量、常量、业务枚举（状态、分页等）
├── pages/
│   ├── apply/index.vue  # 来访申请表单（tabBar「申请」）
│   ├── apply/list.vue   # 申请记录列表
│   ├── apply/detail.vue # 申请详情
│   ├── mine/index.vue   # 我的（tabBar「我的」，含一键登录）
│   ├── mine/car.vue     # 我的车牌号
│   └── help/help.vue    # 帮助说明
├── utils/
│   ├── request.js       # 统一请求封装（拦截器 / 错误提示 / token）
│   ├── storage.js       # 本地缓存（统一前缀 + JSON 序列化）
│   └── validate.js      # 表单校验与时间格式化
├── App.vue              # 全局样式与生命周期
├── main.js
├── manifest.json        # 应用配置（AppID 等）
├── pages.json           # 页面路由与 tabBar
└── uni.scss             # 全局 SCSS 变量
```

## 开发约定（对应开发文档 3.1 前端规范）

- 页面**禁止**直接调用 `uni.request`，统一使用 `@/utils/request.js` 的 `get/post/put/del`。
- 接口统一写在 `src/api/*`，返回业务数据（已剥离 `{ code, msg, data }` 外壳）。
- 后端统一返回格式：`{ code, msg, data }`，`code === 200` 为成功；`401` 自动清理登录态并提示。
- 常量、状态枚举集中在 `src/config/index.js`，禁止在页面里硬编码魔法值。
- 列表页统一支持下拉刷新 + 触底加载；接口失败统一 toast 提示并支持重试。

## 页面与底栏

底栏（tabBar）只有两个入口：

| tab | 页面 | 说明 |
| --- | --- | --- |
| 申请 | `pages/apply/index` | 来访申请表单，提交后进入申请记录 |
| 我的 | `pages/mine/index` | 一键登录、申请记录、车牌号、帮助说明 |

二级页面（顶部返回）：申请记录列表、申请详情、我的车牌号、帮助说明。

## 访客登录

在「申请」或「我的」点击微信一键登录。小程序通过 `uni.login` 获取临时 code，Java 服务向微信换取 OpenID 并查找或创建访客。两端 AppID 需一致，AppSecret 只配置在 Java 服务端。

访客令牌有效期为 30 天，保存在独立的 Redis 命名空间。小程序启动时通过 `/visitor/me` 恢复资料。退出时服务端撤销当前令牌。申请归属由服务端根据令牌确定。

首次申请时手动填写真实姓名、手机号和其他必填信息。手机号仅作为联系方式，未经微信或短信验证。提交成功后记住姓名和手机号，供下次申请使用。对接人需输入完整姓名查找，重名时选择部门。

## 接口

以下路径相对于 `VITE_API_BASE_URL`（含 `/api`），除微信登录外均需访客令牌。

| 接口 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 微信登录 | POST | `/visitor/wx-login-code` | 仅传 code |
| 访客资料 | GET | `/visitor/me` | 姓名、手机号、车牌 |
| 退出 | POST | `/visitor/logout` | 撤销本次登录 |
| 查找对接人 | GET | `/visit-form/contacts` | name 精确匹配 |
| 提交申请 | POST | `/visit-form` | visitEmployer 为员工 ID |
| 我的申请 | GET | `/visit-form/my` | current、size、status |
| 申请详情 | GET | `/visit-form/my/{id}` | 仅本人可见 |
| 删除车牌 | DELETE | `/visitor/car` | 车牌由审批通过的申请更新 |
