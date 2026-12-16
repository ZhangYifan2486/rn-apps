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
│   ├── user.js          # 微信手机号授权登录、访客信息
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
│   ├── mine/index.vue   # 我的（tabBar「我的」，含手机号授权登录）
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
| 我的 | `pages/mine/index` | 手机号授权登录、申请记录、车牌号、帮助说明 |

二级页面（顶部返回）：申请记录列表、申请详情、我的车牌号、帮助说明。

## 访客登录（微信手机号授权）

- 入口：`pages/mine/index.vue` 的 `<button open-type="getPhoneNumber">`。
- 前端流程：`uni.login()` 拿 `code` → 按钮回调拿 `phoneCode` → 一起提交 `/auth/wx/phone-login`。
- 后端流程：用 `code` 换 `openid`，用 `phoneCode` + `access_token` 调微信
  `wxa/business/getuserphonenumber`，拿到手机号后签发自身 token 返回。
- 前端把 `token` 写入本地缓存（`visitor_token`），后续请求由 `src/utils/request.js` 自动带 `Authorization`。
- 「申请记录」「我的车牌号」均要求已登录，未登录会引导到「我的」页。

> 前置条件：获取手机号接口需要**已通过微信认证的企业/组织主体小程序**，个人主体不可用。
> 后端需要正确的 `AppID` / `AppSecret`；本地调试可用测试号，但测试号同样无法获取手机号。

## 待后端确认的接口契约

| 接口 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 手机号授权登录 | POST | `/auth/wx/phone-login` | `{ code, phoneCode }` → `{ token, phone, nickname }` |
| 访客信息 | GET | `/auth/profile` | 按 token 返回当前访客 |
| 退出登录 | POST | `/auth/logout` | 可选实现 |
| 提交来访申请 | POST | `/visitor/apply` | 入参见 `src/api/visitor.js` |
| 我的申请列表 | GET | `/visitor/apply/my` | `phone, status, pageNum, pageSize` |
| 申请详情 | GET | `/visitor/apply/{id}` | |
| 撤销申请 | POST | `/visitor/apply/{id}/cancel` | 可选实现 |
| 车牌列表 | GET | `/visitor/car/list` | 返回 `[{ id, carNumber }]` |
| 新增车牌 | POST | `/visitor/car` | `{ carNumber }`，前端限制最多 3 个 |
| 删除车牌 | DELETE | `/visitor/car/{id}` | |
| 员工列表 | GET | `/staff/list` | 申请表对接人下拉 |
| 帮助内容 | GET | `/notice/visitor-help` | 读取失败使用本地文案兜底 |

> 路径前缀由 `VITE_API_BASE_URL` 决定，如 `http://localhost:8080/api`。
> 实际字段名请与 Java 后端联调后同步调整 `src/api` 与页面字段。
