# Yifan 项目开发要点

> 更新时间：2026-12-20
> 适用仓库：`d:/other/desk/yifan-word`
> 说明：本文档依据当前代码、配置与 SQL 脚本盘点整理，记录**现在的实际实现**，作为开发、联调与后续迭代的参考。早期需求与设想见根目录《厂区访客NFC智能终端系统 开发文档 V3.0（新手友好完整版）.md》，两者不一致时以本文档（代码现状）为准。

---

## 1. 项目概览

### 1.1 目录与各端现状

| 目录 | 作用 | 技术栈 | 现状 |
|---|---|---|---|
| `java-custom/` | 主后端服务 | Java 21、Spring Boot 4.1.1、MyBatis-Plus 3.5.17、MySQL 8、Redis、JJWT 0.13、Spring AI 2.0.0、springdoc 3.1.1、fastjson2 | 已完成：权限/人员/访客/NFC/机房/财产/员工/项目事务/库存商品/态势/AI 助手等接口 |
| `vue3-admin/` | PC 管理后台 | Vue 3.5、Vite 7、Element Plus 2.14、Pinia 3、Vue Router 4、axios；mapbox-gl、ol(OpenLayers)、@xyflow/vue、liquid-glass-js | 已完成：34 个业务页面 + 登录页 + 模板兜底页 |
| `wx-uniapp/` | 访客微信小程序 | uni-app（Vue 3）、Vite 5 | 部分完成：提交申请、微信登录/资料；申请列表/详情/车牌为本地占位 |
| `rn-apps/` | 员工移动端（React Native，仅 Android/iOS） | RN 0.81、React 19、React Navigation 7、Redux 5、MMKV、`react-native-bottom-tabs`（iOS 原生底栏） | 已完成：职员登录、事务/待办、考勤、财账、聊天/系统通知、我的、接口服务器设置；Android 自定义底栏，iOS 系统原生玻璃底栏；已移除 H5/Web 支持 |
| 根目录 | 环境脚本与文档 | `MySQL.bat`、`redis.bat`、旧开发文档 | MySQL 8.0.46 与 Redis 5 本地运行；无 Express 后端代码入库 |

### 1.2 本地运行环境

| 项 | 约定 |
|---|---|
| 后端端口 | `8080`（`server.port`），Swagger：`http://localhost:8080/swagger-ui.html`，OpenAPI：`/v3/api-docs` |
| 数据库 | MySQL 8.0.46，库 `java_custom`；`application.yml` 使用 `jdbc:mysql://[::1]:3306/java_custom`（**必须用 `[::1]`**，`127.0.0.1` 会被本机 phpstudy 的 MySQL 占用）；本地默认账号见 `application.yml` |
| 启动脚本 | 根目录 `MySQL.bat`（`mysql-8.0.46-winx64\bin\mysqld --console`）、`redis.bat`（`Redis-x64-5.0.14.1\redis-server.exe`） |
| Redis | `localhost:6379` db0，用于登录 token 存储与登录失败计数；TTL 与 JWT 有效期一致（24h） |
| 后端编译 | `mvn -s settings.xml -Dmaven.repo.local=repo compile`（仓库自带 `java-custom/repo` 本地依赖目录；`.vscode/settings.json` 已指定 `settings.xml`） |
| 管理后台 | `cd vue3-admin && npm run dev`（5173，`vite.config.js` 代理 `/api`、`/public` → `http://localhost:8080`）；`npm run build` 构建 |
| 小程序 | `wx-uniapp` 使用 `VITE_API_BASE_URL`，默认 `http://localhost:8080/api`；脚本 `dev:mp-weixin` / `build:mp-weixin` / `dev:h5` |
| 员工端 | `cd rn-apps && npm install --legacy-peer-deps`；Android `npm run android`，iOS 需 macOS + Xcode 26（云端打包见 7.2）；默认接口 `http://192.168.5.47:8080`（`app.json.defaultServerUrl`，可在 App 内「接口设置」修改） |
| 数据库脚本 | `java-custom/src/main/resources/db/*.sql`，手工执行；所有建表均为 `CREATE TABLE IF NOT EXISTS`，菜单写入为幂等写法（`NOT EXISTS` 插入 + `UPDATE` 修正 + 重算 admin 角色菜单） |

### 1.3 `application.yml` 关键配置

| 配置组 | 要点 |
|---|---|
| `spring.datasource` | MySQL + Hikari（`pool-name=JavaCustomHikariPool`，connection-timeout 5s，max 10 / min-idle 5）；注释含达梦切换示例 |
| `spring.data.redis` | localhost:6379 db0，timeout 5000ms |
| `spring.ai.model.*` | 全部设为 `none`，关闭 OpenAI 自动配置；模型地址/Key/模型名运行时从 `sys_agent_config` 读取，避免未配置默认 Key 时启动失败 |
| `mybatis-plus` | `map-underscore-to-camel-case: true`、`id-type: auto`、无自定义 XML（全部 `BaseMapper`） |
| `app.exception.include-stacktrace` | 开发环境 `true`（异常响应 `info` 携带堆栈） |
| `app.wechat` | 微信小程序 AppID/Secret 与接口地址（`WechatProperties`），用于 code 换 openid、获取手机号 |
| `app.security.jwt` | 签名密钥（HS256 要求 ≥32 字节）、`expire-hours: 24`、`issuer: java-custom` |
| `app.security.password` | 长度 6–64，`require-complexity: false`，PBKDF2 迭代 100000 次 |
| `app.security.login` | 连续失败 5 次锁定 15 分钟 |
| `app.security.headers` | 开启安全响应头（`X-Frame-Options: DENY`、`Referrer-Policy: no-referrer` 等） |
| `springdoc` | 扫描 `com.example.javacustom.controller`，tags/operations 按字母排序 |
| 未显式配置项 | `app.product-image-directory`、`app.todo-image-directory`、`app.property-icon-directory`、`app.property-reservation-image-directory`、`datacenter.monitor.interval-ms`（默认 30000）/`initial-delay-ms`（5000） |

### 1.4 后端技术依赖（`pom.xml`）

- Spring Boot `4.1.1` + Java `21`
- Web / Validation / Test
- MyBatis-Plus `mybatis-plus-spring-boot4-starter:3.5.17` + `mybatis-plus-jsqlparser:3.5.17`
- MySQL `mysql-connector-j`、达梦 `DmJdbcDriver18:8.1.3.140`（runtime）
- Redis（`spring-boot-starter-data-redis`）
- JJWT `0.13.0`（api/impl/jackson）
- Spring AI `spring-ai-starter-model-openai:2.0.0`
- `springdoc-openapi-starter-webmvc-ui:3.1.1`、`fastjson2:2.0.65`、Lombok

---

## 2. 后端架构与通用约定

### 2.1 分层结构

`controller`（19 个）→ `service` / `service/impl` → `mapper`（MyBatis-Plus `BaseMapper`，36 个）→ `entity`（36 个，`@TableName` 对应表）。
请求/响应 DTO 位于 `dto` 包，使用 `jakarta.validation` 注解校验；Service 抛出 `BusinessException`。

### 2.2 统一响应与异常

- 统一返回 `ApiResponse<T>`：`{ code, message, data, info }`
  - 成功：`ApiResponse.success(data)` 或 `ApiResponse.success("提示语", data)`，`code = 200`，`message = "success"` 或自定义提示
  - 错误码：`200` 成功 / `400` 参数错误 / `401` 未认证 / `403` 无权限 / `404` 不存在 / `429` 请求过频 / `500` 服务器错误
- 业务异常：`throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "提示")`
- `support/GlobalExceptionHandler`（`@RestControllerAdvice`）：
  - `BusinessException` → 对应 code
  - `MethodArgumentNotValidException` → 400 + 首条字段校验错误
  - 其他 → 500
  - HTTP 状态码与 body 的 `code` 保持一致；失败时 `info` 附带异常信息（由配置控制是否含堆栈）
- 免登录注解：`@IgnoreToken`（类或方法级，Swagger 不显示锁）

### 2.3 分页约定

- MyBatis-Plus `PaginationInnerInterceptor` + `IPage<T>`
- 请求参数：`current`（默认 1）、`size`（默认 10；日志类默认 20）；返回 MyBatis-Plus 分页 JSON（`records`、`total`、`current`、`size` 等）

### 2.4 认证、会话与权限

#### 登录与会话
- 管理员：`POST /api/admin/login`；职员：`POST /api/staff/login`（均 `@IgnoreToken`）
- 密码：`PBKDF2WithHmacSHA256` + 随机盐，格式 `pbkdf2$迭代次数$盐$密文`，兼容历史 MD5 并在登录成功后自动升级
- 登录失败：`LoginAttemptGuard` 基于 Redis 计数（`java-custom:login:fail:{小写用户名}`），达 5 次返回 429
- Token：JWT HS256，claims 含 `username`、`userType`（`ADMIN` / `STAFF`）；服务端同时在 Redis 保存 token→username 与 username→token 集合（`TokenStore`）
- `JwtInterceptor` 校验流程：`@IgnoreToken` 放行 → 提取 `Authorization: Bearer xxx` → 解析 JWT → 校验 Redis 会话存在 → 判定 `userType`（旧 token 按表反查）→ 写入请求属性
- 退出登录：删除当前 token；修改/重置密码、删除账号：清除该用户名下全部会话

#### 权限规则
- `JWT` 中 `userType = STAFF` 的职员访问管理接口时，只有 `JwtInterceptor.isStaffEndpointAllowed(method, path)` 白名单内的接口放行：
  - `/api/agent` 及 `/api/agent/**`（配置接口在 Controller 内再校验系统管理员）
  - `/api/projects`、`/api/projects/**`、`/api/tasks`、`/api/tasks/**`
  - `/api/todos`、`/api/todos/**`（待办管理：管理员与职员均可使用，数据按创建人隔离，仅创建人可见本人待办）
  - `POST /api/staff/logout`、`POST /api/staff/password`、`GET /api/staff/me`、`GET /api/staff/navigation`、`PUT /api/staff/me/car`
  - `GET /api/nfc-device/my`、`POST /api/nfc-device/issue-to-staff|issue-to-visitor`、`POST /api/nfc-device/{id}/recycle|disable`
  - `GET /api/employee/**` 全部；`POST /api/employee/(attendance|leaves|overtimes|trips|fieldworks|reimbursements)`；`POST /api/employee/(attendance|leaves|reimbursements)/{id}/audit`
  - `/api/datacenter/**`、`/api/dict/**`：先放行，再由 preHandle 限制仅 `sys_staff.role = "1"`（leader）可访问
  - 兜底仅 `POST /api/visit-form/{id}/audit`
  - **其余职员一律 403**（「职员账号无权访问此管理接口」）
- 管理员专属（业务层二次校验）：
  - 财产管理全部接口：`PropertyAuthorizationService.requireSystemAdmin`
  - Agent 配置/预览管理：`AgentAccessService.requireSystemAdmin`
  - 项目创建/状态变更/删除：`ProjectTaskAuthorizationService.requireProjectAdministrator`
- 免登录接口（`@IgnoreToken`）：
  - `POST /api/admin/login`、`POST /api/staff/login`、`GET /api/test`
  - 访客小程序：`POST /api/visit-form`、`PUT /api/visit-form/{id}`、`GET /api/visit-form/my`、`POST /api/visitor/wx-login`、`POST /api/visitor/wx-login-code`、`POST /api/visitor/complete`、`GET /api/visitor/openid/{openid}`、`DELETE /api/visitor/car`
  - 终端校验：`POST /api/nfc-device/verify`

### 2.5 安全与日志过滤器

| 类 | 作用 |
|---|---|
| `config/SecurityHeaderFilter` | 增加 `X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy: no-referrer`、`X-XSS-Protection: 0`；`/api/` 响应加 `Cache-Control: no-store` |
| `config/RequestLogFilter` | 按天写入 `public/requestLog/yyyy-MM-dd.log`（单文件上限 1MB），Authorization 与密码字段脱敏；跳过 `/public/`、swagger、`/api/property/` |
| `config/WebMvcConfig` | 拦截 `/**`，放行 `/public/**`（映射到 `java-custom/public`）、swagger、`/error`、`/favicon.ico`；注册请求日志 Filter |
| `utils/PasswordPolicy` | 密码长度/复杂度校验 |
| `utils/CarPlateUtil` | 车牌规范化处理 |
| `utils/IpAddressValidator` | 服务器 IP 校验 |

### 2.6 定时任务

- `service/DatacenterMonitor`（`@EnableScheduling`）：默认每 30s 对 `datacenter_server` 做 ICMP `isReachable`（800ms 超时），对 `datacenter_server_service` 做 TCP 端口探测；8 线程池，结果缓存在内存 `ConcurrentHashMap`，通过服务器列表接口返回 `pingStatus / pingLatencyMs / lastPingAt` 及服务运行状态。

### 2.7 文件上传约定

所有上传文件保存到 `java-custom/public/` 下（不存数据库二进制），返回 URL 前缀：

| 上传服务 | 目录 | URL 前缀 | 说明/限制 |
|---|---|---|---|
| `ProductImageService`（`POST /api/products/image`） | `public/product-images/` | `/public/product-images/{uuid}.png\|jpg\|gif` | ≤5MB、仅 PNG/JPG/GIF、宽高 ≤4096 |
| `TodoImageService`（`POST /api/todos/image`） | `public/todo-images/` | `/public/todo-images/{uuid}.png\|jpg\|gif` | ≤5MB、仅 PNG/JPG/GIF、宽高 ≤4096；待办图片字段也可填外部链接 |
| `PropertyIconService`（`POST /api/property/icons`） | `public/property-icons/` | `/public/property-icons/{fileName}` | 同上 |
| `PropertyReservationImageService`（`POST /api/property/reservations/images`） | `public/images/` | `/public/images/{fileName}` | 同上 |
| `AgentAttachmentService` | 不落盘（对话内 base64 内存处理） | — | 最多 4 个、单文件 5MB、总计 12MB |
| `RequestLogFilter` | `public/requestLog/` | `/public/requestLog/...` | 请求日志按天切分 |

---

## 3. 数据库设计

### 3.1 SQL 脚本一览（`java-custom/src/main/resources/db/`）

| 脚本 | 作用 |
|---|---|
| `sys_menu.sql` | 建 `sys_menu` 菜单表 |
| `sys_department.sql` | 建 `sys_department` + 初始化 7 个部门 + 二级菜单「部门管理」 |
| `dict_management.sql` | 建 `sys_dict`（含 `value_type`，`dict_value` 为 TEXT）+ 旧库补列/扩列迁移 + 上下班时间与待办分类（`todo_category`）字典 + 二级菜单「字典管理」+ leader 角色追加字典权限 |
| `visitor_menu.sql` | 一级菜单「访客业务」，并修正 visitors / visit-forms 子菜单归属与排序 |
| `system_menu.sql` | 一级菜单「系统管理」，修正 menus 归属，新增二级菜单「登录日志」 |
| `property_management.sql` | 建 8 张财产类表 + 资金分类初始化 + 一级菜单「财产管理」及 6 个二级菜单 + 旧库补列/清理存储过程 |
| `project_task_management.sql` | 建 project / project_task / project_task_member + 一级菜单「项目事务管理」及 2 个二级菜单 |
| `datacenter_management.sql` | 建 datacenter_site / server / service + 一级菜单「机房管理」及 2 个二级菜单 + 经纬度补列过程 |
| `employee_management.sql` | 建 6 张员工类表 + 一级菜单「员工管理」及 7 个二级菜单 + 考勤 status 补列过程 |
| `inventory_product_management.sql` | 建 biz_inventory / biz_product / biz_inventory_log + 一级菜单「市场管理」及 2 个二级菜单（库存管理、商品管理） |
| `todo_management.sql` | 建 `biz_todo`（`task_id` 外键指向 `project_task.id`，删除事务时自动置空）+ 二级菜单「待办管理」（挂在「项目事务管理」下，sort 3）；需在 `project_task_management.sql` 之后执行 |
| `nfc_menu.sql` | 二级菜单「NFC 管理」，挂在「财产管理」下 |
| `situation_menu.sql` | 一级菜单「态势信息」（sort_order = -1，置顶） |
| `agent_management.sql` | 建 `sys_agent_config`（含默认 DeepSeek 配置）、`sys_agent_preview` 和 `sys_agent_role_permission`。服务端启动时也会 `CREATE TABLE IF NOT EXISTS` 并初始化默认配置 |
| `agent_menu.sql` | 一级菜单「AI 助手配置」（sort_order = 0），并把原 sort 0 的「管理后台」后移为 1 |

**注意**：`sys_admin`、`sys_staff`、`sys_role`、`login_log`、`visitor_apply`、`visit_form`、`nfc_device` 这 7 张基础表在本仓库**没有建表 SQL**（实体与 Mapper 已存在），来自既有数据库；本仓库 SQL 共建 34 张表（含消息、聊天及 AI 权限表）。

### 3.2 数据表清单（共 36 张，含基础表）

#### 系统与权限

| 表 | 实体 | 说明与关键字段 |
|---|---|---|
| `sys_admin` | `SysAdmin` | 管理员：username、password（PBKDF2）、role（Integer）、updated_at（SQL 缺失） |
| `sys_staff` | `SysStaff` | 职员：name、username、password（空=不可登录）、phone、id_number、role（"1"=leader，"保安"=可发放 NFC）、sex、dept、car；非表字段 `loginable`（SQL 缺失） |
| `sys_role` | `SysRole` | 角色：name、menu（菜单 ID JSON 数组，如 `[1,2,3]`）；id=0 admin、id=1 leader（SQL 缺失） |
| `sys_menu` | `SysMenu` | 菜单：parent_id、name、route_name、path、component、icon、menu_level(1–3)、sort_order、status、visible、keep_alive、permission；唯一键 `route_name` |
| `sys_department` | `SysDepartment` | 部门：name(唯一)、leader、phone、description、status、sort_order；初始 7 个部门 |
| `sys_dict` | `SysDict` | 系统字典：dict_key(唯一)、dict_value(TEXT，文本或 JSON 字符串)、value_type(TEXT 文本/OBJECT 对象/ARRAY 数组，默认 TEXT)、label、remark |
| `login_log` | `LoginLog` | 登录日志：login_time、username（SQL 缺失） |

#### 访客与 NFC

| 表 | 实体 | 说明与关键字段 |
|---|---|---|
| `visitor_apply` | `Visitor` | 访客：name、phone、id_number、company、car、门岗/事由、start_time、end_time、remark、openid（SQL 缺失） |
| `visit_form` | `VisitForm` | 访客申请单：visitor_id、phone、id_number、do_what、status（待审批/已通过/已拒绝）、start_time、end_time、from_company、have_compouter（携带电脑）、car、work_location、visit_employer（被访职员 `sys_staff.id` 字符串）（SQL 缺失） |
| `nfc_device` | `NfcDevice` | NFC 设备：sn、mac、visitor_id、from_employer（持有/发放员工）、status、start_time、end_time、last_connect、last_read（SQL 缺失） |

#### 机房（3 张）

| 表 | 说明 |
|---|---|
| `datacenter_site` | 机房场地：name(唯一)、address、longitude/latitude（WGS84）、description |
| `datacenter_server` | 服务器：name、ip_address、network_type（PUBLIC/INTERNAL）、site_id（FK→site，RESTRICT）、description；运行期附加 `pingStatus/lastPingAt/pingLatencyMs/services` |
| `datacenter_server_service` | 服务器已登记服务：server_id（FK CASCADE）、name、port（唯一约束 server_id+port）、description、sort_order |

#### 财产（8 张）

| 表 | 说明 |
|---|---|
| `property_fund` | 资金账户：name、account_name、account_number、icon、balance、manager_staff_id、owner_staff_id、status（ACTIVE/ARCHIVED）、created_by |
| `property_fund_category` | 资金分类：name(唯一)、description、sort_order、status；预置：工资/办公/采购/差旅/报销/其他 |
| `property_fund_log` | 资金流水：fund_id(FK RESTRICT)、action、amount、category/category_id、responsible_staff_id、proof_image_url、location、occurred_at、recipient、balance_before/after、operator_username、remark |
| `property_asset` | 资产（树）：parent_id 自引用、name、category、icon、estimated_value、purchase_price、purchase_date、manager_staff_id、owner_staff_id、status（ACTIVE/CONSUMED/ARCHIVED）、created_by |
| `property_asset_log` | 资产操作记录：asset_id(FK RESTRICT)、action、amount、value_before/after、status_before/after、operator_username、remark |
| `property_reservation` | 预定物品：name、image_url、customer、contact、status（UNPUBLISHED/RESERVING/PRODUCING/FINAL_PAYMENT/COMPLETED）、total_amount、deposit_amount、start_date、expected_date、owner_staff_id、description、remark、sort_order |
| `property_reservation_log` | 预定操作记录：reservation_id(FK CASCADE)、action、status_before/after、operator_username、remark |
| `property_subscription` | 虚拟订阅：name、url、price、usage_amount、total_amount、start_date、end_date、remark |

#### 员工管理（6 张，外键均指向 `sys_staff` CASCADE）

| 表 | 说明 |
|---|---|
| `attendance_record` | 考勤补卡：staff_id、work_date（唯一 staff+date）、check_in、check_out、remark、status（PENDING/APPROVED/REJECTED） |
| `leave_record` | 请假：staff_id、leave_type（事假/病假/年假/调休/婚假/产假/其他）、起止时间、reason、status |
| `overtime_record` | 加班：staff_id、work_date、start_time、end_time、hours（服务端按起止时间计算）、reason |
| `business_trip` | 出差：staff_id、destination、start_date、end_date、reason |
| `field_work_record` | 外勤：staff_id、work_date、location、start_time、end_time、reason |
| `reimbursement_record` | 报销：staff_id、category（差旅/办公/招待/交通/其他）、amount、occurred_date、reason、status |

#### 项目、事务与待办（4 张）

| 表 | 说明 |
|---|---|
| `project` | 项目：name、description、status（ACTIVE/ARCHIVED/DISCARDED，默认 ACTIVE）、created_by、created_at、updated_at |
| `project_task` | 项目事务：project_id(FK CASCADE)、parent_id 自引用(CASCADE)、relation_type（CHILD/BRANCH 等）、name、detail、description、owner_staff_id(FK→sys_staff)、start_date、end_date、status（TODO/IN_PROGRESS/COMPLETED/CANCELLED）；非表字段 `participantStaffIds`、`children` |
| `project_task_member` | 事务参与人员：task_id(FK CASCADE)、staff_id，唯一键 (task_id, staff_id) |
| `biz_todo` | 待办（仅创建人可见）：title、description、status（CREATED 已创建/PROCESSING 办理中/COMPLETED 已完结）、category（分类，取自字典 `todo_category` 数组）、image_url（上传地址或外部链接）、start_date、end_date、task_id（FK→project_task，ON DELETE SET NULL，可不绑定）、owner_username + owner_user_type（创建人，可见性与管理权限依据）、created_at、updated_at；索引 owner(status/category/task) |

#### 市场管理：库存与商品（3 张）

| 表 | 说明 |
|---|---|
| `biz_inventory` | 库存记录：sku、product_name、spec、color、size、warehouse、warehouse_location、warehouse_keeper、quantity(INT 默认 0)、remark、created_at、updated_at；唯一键 `uk_biz_inventory_sku_warehouse(sku, warehouse)` |
| `biz_inventory_log` | 出入库流水：inventory_id、sku/product_name/spec/color/size/warehouse/warehouse_location（冗余快照）、change_type（INCREASE/DECREASE）、quantity（绝对值）、before_quantity、after_quantity、operator、remark、created_at；索引 inventory_id、created_at；旧库缺少 remark 列需执行 `ALTER TABLE ... ADD COLUMN remark VARCHAR(500)` |
| `biz_product` | 商品：sku(唯一)、name、main_image、front_url、back_url、inventory_id（普通索引，无外键）、remark、created_at、updated_at |

#### AI 助手（3 张）

| 表 | 说明 |
|---|---|
| `sys_agent_config` | 单行配置（id=1）：name、provider（openai-compatible）、base_url、api_key、model、system_prompt、temperature、max_tokens、max_tool_rounds、enabled、welcome_message；默认 DeepSeek：`https://api.deepseek.com/v1` + `deepseek-chat` |
| `sys_agent_role_permission` | 按角色存储 AI 授权。主键为 `role_id`，`grants_json` 保存子菜单路由和操作类型的组合 |
| `sys_agent_preview` | 批量操作预览：conversation_id、owner_username、owner_user_type、action、title、summary、payload/items/result（JSON）、status（PENDING/PROCESSING/EXECUTED/CANCELLED/EXPIRED）、created_at、expires_at、executed_at；索引 owner_username、conversation_id |

### 3.3 字典项（`sys_dict`）

> 字典值类型（`value_type`）：`TEXT` 文本（默认）、`OBJECT` 对象（可再嵌套一层对象，子对象内仅支持简单值）、`ARRAY` 数组（元素仅支持文本/数字/布尔）。`OBJECT`/`ARRAY` 的 `dict_value` 保存紧凑 JSON 字符串（`TEXT` 列）。

| dict_key | 默认值 | label | value_type | 用途 |
|---|---|---|---|---|
| `work_start_time` | `08:00` | 上班时间 | TEXT | 员工状态计算：晚于该时间打卡视为迟到（仅文本，HH:mm 校验） |
| `work_end_time` | `17:00` | 下班时间 | TEXT | 员工状态计算：早于该时间打下班卡视为早退，超过仍未打下班卡视为未退（仅文本，HH:mm 校验） |
| `task_current_project_id` | 无预置（运行时自动创建/更新） | 事务管理当前项目 | TEXT | 保存事务管理页面当前选中的项目 ID；首次选择时后端自动插入该字典项 |
| `todo_category` | `["日常工作","采购","招聘","培训","安全检查","其他"]` | 待办分类 | ARRAY | 待办管理页面的分类下拉选项，在字典管理中以数组类型增删编辑 |

### 3.4 当前菜单树（由各 SQL 初始化，按 sort_order）

> 菜单完全由数据库驱动，前端仅按 `path` 匹配路由。

| 一级菜单（sort） | route_name / path | 二级菜单（sort → route_name） |
|---|---|---|
| 态势信息（-1） | `situation` / `/situation` | —（页面直接挂一级，component=`views/SituationView.vue`） |
| AI 助手配置（0） | `agent-config` / `/agent-config` | —（直接挂一级，component=`views/AgentConfigView.vue`） |
| 管理后台（1） | 既有库菜单（非 db/ 脚本定义） | 由既有库配置（含工作台等） |
| 访客业务（8） | `visitor-center` / `/visitor-center`（容器） | 1 `visitors` 访客管理；2 `visit-forms` 申请单管理 |
| 系统管理（9） | `system-management`（容器） | 1 `menus` 菜单管理；2 `login-logs` 登录日志；3 `dictionaries` 字典管理；7 `departments` 部门管理（parent_id 硬编码为 1，依赖系统管理 id=1） |
| 财产管理（10） | `property-management`（容器） | 1 `property-assets`；2 `property-funds`；3 `property-logs`；4 `property-categories`；5 `property-reservations`；5 `nfc-devices`；6 `property-subscriptions` |
| 项目事务管理（10） | `project-task-management`（容器） | 1 `projects` 项目管理；2 `tasks` 事务管理；3 `todos` 待办管理（`views/TodosView.vue`） |
| 机房管理（11） | `datacenter-management`（容器） | 1 `datacenter-servers` 服务器管理；2 `datacenter-sites` 场地管理 |
| 员工管理（12） | `employee-management`（容器） | 1 考勤记录；2 员工状态；3 请假管理；4 加班管理；5 出差管理；6 外勤管理；7 报销管理 |
| 市场管理（13） | `market-management` / `/market-management`（容器） | 1 `inventory` 库存管理；2 `products` 商品管理 |

已知菜单数据注意点：
- 「财产管理」与「项目事务管理」sort_order 同为 10；「预定管理」与「NFC 管理」在财产管理下 sort_order 同为 5。
- `sys_menu.permission` 字段目前全为 NULL 且前端未消费；`keep_alive` 字段前端也未消费（KeepAlive 固定缓存 `SituationView`）。
- 每个脚本结尾都会把 `admin`（id=0）角色的 `menu` 重算为全量菜单 ID 数组；`leader`（id=1）仅在 `dict_management.sql` 中追加「字典管理」权限。

### 3.5 其他初始化数据

- 部门：行政部、人事部、财务部、技术部、市场部、运营部、安保部
- 资金分类：工资、办公、采购、差旅、报销、其他
- AI 配置：默认 id=1「Yifan 智能助手」，provider `openai-compatible`，baseUrl `https://api.deepseek.com/v1`，model `deepseek-chat`，temperature 0.2，maxTokens 2048，maxToolRounds 6，enabled 1
- `sys_admin`、`sys_role`（admin/leader）初始数据由既有数据库提供，不在仓库脚本中

---

## 4. 后端接口清单

> 所有接口返回 `ApiResponse<T>`；路径为完整路径；标 `[免登录]` 的可不带 token。

### 4.1 认证与账号

#### 管理员 `/api/admin`（`SysAdminController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/admin/login` | `[免登录]` 管理员登录，返回 JWT 并写登录日志 |
| POST | `/api/admin/logout` | 退出登录，当前 token 失效 |
| POST | `/api/admin/password` | 修改本人密码，成功后所有会话下线 |
| GET | `/api/admin/page` | 管理员分页 |
| GET | `/api/admin/{id}` | 管理员详情 |
| POST | `/api/admin` | 新增管理员（密码策略 + PBKDF2） |
| PUT | `/api/admin/{id}` | 更新管理员 |
| DELETE | `/api/admin/{id}` | 删除管理员 |

#### 职员 `/api/staff`（`StaffController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/staff/login` | `[免登录]` 职员 APP/后台登录，返回 JWT |
| POST | `/api/staff/logout` | 退出登录 |
| POST | `/api/staff/password` | 修改本人密码并强制所有会话下线 |
| GET | `/api/staff/me` | 本人资料（含车牌、role） |
| PUT | `/api/staff/me/car` | 新增/修改/删除本人车牌（传空删除） |
| GET | `/api/staff/navigation` | 当前职员角色的导航菜单树 |
| GET | `/api/staff/page` | 职员分页（name/dept） |
| GET | `/api/staff/{id}` | 职员详情 |
| POST | `/api/staff` | 新增职员（`loginable` 控制是否要求账号密码） |
| PUT | `/api/staff/{id}` | 更新职员 |
| DELETE | `/api/staff/{id}` | 删除职员 |
| POST | `/api/staff/{id}/password` | 管理员为职员设置/重置登录账号密码 |

### 4.2 角色、菜单、部门、字典、日志

#### 角色 `/api/role`（`SysRoleController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/role/page` | 角色分页 |
| GET | `/api/role/{id}` | 角色详情 |
| GET | `/api/role/{id}/menu-tree` | 角色菜单树 + 已选菜单 |
| POST | `/api/role` | 新增角色 |
| PUT | `/api/role/{id}` | 更新角色 |
| PUT | `/api/role/{id}/menus` | 保存角色菜单勾选 |
| DELETE | `/api/role/{id}` | 删除角色 |

#### 菜单 `/api/menu`（`SysMenuController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/menu/tree` | 全量菜单管理树（含禁用/隐藏） |
| GET | `/api/menu/navigation` | 当前角色已授权的启用可见菜单树（管理员导航） |
| GET | `/api/menu/{id}` | 菜单详情 |
| POST | `/api/menu` | 新增菜单 |
| PUT | `/api/menu/{id}` | 更新菜单 |
| DELETE | `/api/menu/{id}` | 删除菜单（有子菜单需先删子级） |

#### 部门 `/api/department`（`SysDepartmentController`）
`GET /api/department` 列表、`GET /api/department/{id}` 详情、`POST /api/department` 新增、`PUT /api/department/{id}` 更新、`DELETE /api/department/{id}` 删除（有职员归属时禁止删除）。

#### 字典 `/api/dict`（`SysDictController`，职员仅 leader）
`GET /api/dict/page` 分页（keyword）、`GET /api/dict/{id}`、`POST /api/dict`、`PUT /api/dict/{id}`、`DELETE /api/dict/{id}`。新增/更新 DTO 支持 `valueType`（`TEXT`/`OBJECT`/`ARRAY`，缺省 `TEXT`）：`ARRAY` 需合法非空 JSON 数组且元素仅为简单值；`OBJECT` 需合法非空 JSON 对象，字段值可再嵌套一层对象（子对象内仅简单值）；时间类字典仅支持 `TEXT` 并校验 `HH:mm`；`OBJECT`/`ARRAY` 保存为紧凑 JSON 字符串。

#### 登录日志 `/api/login-log`（`LoginLogController`）
`GET /api/login-log/page` 分页（username 模糊，按时间倒序）。

### 4.3 项目与事务 `/api`（`ProjectTaskController`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/projects` | 项目列表（按 ADMIN/STAFF 身份过滤） |
| POST | `/api/projects` | 新建项目（仅管理员） |
| PUT | `/api/projects/{id}/status` | 更新项目状态（ACTIVE/ARCHIVED/DISCARDED，仅管理员） |
| DELETE | `/api/projects/{id}` | 永久删除项目及其事务（仅管理员） |
| GET | `/api/projects/current` | 获取事务管理当前项目（读字典 `task_current_project_id`，不存在或已归档返回 null） |
| PUT | `/api/projects/current` | 保存当前项目 `{ "projectId": 1 }`（已归档项目拒绝） |
| GET | `/api/projects/staff-options` | 员工下拉选项（id/name/department） |
| GET | `/api/projects/{projectId}/tasks` | 某项目下事务树（职员仅返回自己可见的事务） |
| GET | `/api/tasks/{id}/tree` | 单条事务树（含 children，拓扑图数据源） |
| POST | `/api/tasks` | 新建事务（含子事务/分支；已归档或废弃项目禁止新增） |
| PUT | `/api/tasks/{id}` | 更新事务 |
| PUT | `/api/tasks/{id}/status` | 更新事务状态（TODO/IN_PROGRESS/COMPLETED/CANCELLED；有未完成子事务不能完结） |

### 4.4 库存与商品

#### `/api/inventory`（`InventoryController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/inventory` | 库存列表（`keyword` 模糊匹配 SKU/商品名/规格/颜色/大小/仓库等，`warehouse` 仓库筛选） |
| GET | `/api/inventory/logs` | 出入库流水（`inventoryId`、`keyword`、`changeType`=INCREASE/DECREASE；最多返回 500 条） |
| GET | `/api/inventory/{id}` | 库存详情 |
| POST | `/api/inventory` | 新增库存记录（同仓库 SKU 唯一） |
| PUT | `/api/inventory/{id}` | 更新库存记录（数量变化自动写流水） |
| DELETE | `/api/inventory/{id}` | 删除库存记录（被商品绑定时禁止删除） |
| POST | `/api/inventory/{id}/adjust` | 库存增加/扣减：`{ "delta": 1, "remark": "采购入库" }`，delta 正增负减，校验库存不为负/不超上限，记录流水与操作人 |

#### `/api/products`（`ProductController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/products` | 商品列表（`keyword`），附带绑定库存的展示字段 |
| GET | `/api/products/{id}` | 商品详情 |
| POST | `/api/products` | 新建商品（SKU 唯一） |
| PUT | `/api/products/{id}` | 更新商品 |
| DELETE | `/api/products/{id}` | 删除商品 |
| POST | `/api/products/image` | 上传商品主图（`@RequestPart("file")`，≤5MB） |

### 4.5 机房 `/api/datacenter`（`DatacenterController`，职员仅 leader）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/datacenter/sites` | 场地列表 |
| POST | `/api/datacenter/sites` | 新增场地（含经纬度） |
| PUT | `/api/datacenter/sites/{id}` | 更新场地 |
| DELETE | `/api/datacenter/sites/{id}` | 删除场地（已绑定服务器时提示） |
| GET | `/api/datacenter/servers` | 服务器列表（含实时 ping 状态、延迟、已登记服务） |
| POST | `/api/datacenter/servers` | 新增服务器 |
| PUT | `/api/datacenter/servers/{id}` | 更新服务器 |
| DELETE | `/api/datacenter/servers/{id}` | 删除服务器 |
| POST | `/api/datacenter/servers/{serverId}/services` | 新增已登记服务（端口 1–65535，同服务器端口唯一） |
| PUT | `/api/datacenter/servers/{serverId}/services/{serviceId}` | 更新服务 |
| DELETE | `/api/datacenter/servers/{serverId}/services/{serviceId}` | 删除服务 |

### 4.6 员工管理 `/api/employee`（`EmployeeManagementController`）

**数据范围**：管理员全部；leader 本部门；普通职员仅本人。

| 模块 | 方法与路径 | 说明 |
|---|---|---|
| 考勤 | `GET /api/employee/attendance/page` | 考勤分页（权限范围内） |
| | `POST /api/employee/attendance` | 补录考勤：管理员直接生效，职员提交进入待审批 |
| | `PUT /api/employee/attendance/{id}` | 更新考勤 |
| | `POST /api/employee/attendance/{id}/audit` | 审批补卡（APPROVED/REJECTED，仅管理员/leader） |
| | `DELETE /api/employee/attendance/{id}` | 删除考勤 |
| 员工状态 | `GET /api/employee/status/page` | 按日期推算状态：准点/迟到/请假/早退/下班/未退（无打卡按迟到；依据字典上下班时间） |
| 请假 | `GET /api/employee/leaves/page` | 请假分页 |
| | `POST /api/employee/leaves` | 提交请假（职员自动归属本人，待审批） |
| | `PUT /api/employee/leaves/{id}` | 更新请假 |
| | `POST /api/employee/leaves/{id}/audit` | 审批请假 |
| | `DELETE /api/employee/leaves/{id}` | 删除请假 |
| 加班 | `GET /api/employee/overtimes/page` | 加班分页 |
| | `POST /api/employee/overtimes` | 新增加班（时长服务端按起止时间计算） |
| | `PUT /api/employee/overtimes/{id}` | 更新加班 |
| | `DELETE /api/employee/overtimes/{id}` | 删除加班 |
| 出差 | `GET /api/employee/trips/page` | 出差分页 |
| | `POST /api/employee/trips` | 新增出差 |
| | `PUT /api/employee/trips/{id}` | 更新出差 |
| | `DELETE /api/employee/trips/{id}` | 删除出差 |
| 外勤 | `GET /api/employee/fieldworks/page` | 外勤分页 |
| | `POST /api/employee/fieldworks` | 新增外勤 |
| | `PUT /api/employee/fieldworks/{id}` | 更新外勤 |
| | `DELETE /api/employee/fieldworks/{id}` | 删除外勤 |
| 报销 | `GET /api/employee/reimbursements/page` | 报销分页 |
| | `POST /api/employee/reimbursements` | 提交报销（待审批） |
| | `PUT /api/employee/reimbursements/{id}` | 更新报销 |
| | `POST /api/employee/reimbursements/{id}/audit` | 审批报销 |
| | `DELETE /api/employee/reimbursements/{id}` | 删除报销 |

### 4.7 财产管理 `/api/property`（`PropertyController`，全部仅系统管理员）

| 模块 | 方法与路径 | 说明 |
|---|---|---|
| 通用 | `GET /api/property/staff-options` | 员工下拉选项 |
| | `POST /api/property/icons` | 上传资产/资金图标 |
| 分类 | `GET /api/property/categories` | 分类列表（可按 status 过滤） |
| | `GET /api/property/categories/options` | 启用中的分类选项 |
| | `GET /api/property/categories/{id}` | 分类详情 |
| | `POST /api/property/categories` | 新建分类 |
| | `PUT /api/property/categories/{id}` | 更新分类 |
| | `DELETE /api/property/categories/{id}` | 停用分类（保留历史流水） |
| 资金账户 | `GET /api/property/funds/page` | 资金账户分页 |
| | `GET /api/property/funds/options` | 资金账户下拉 |
| | `GET /api/property/funds/{id}` | 账户详情 |
| | `POST /api/property/funds` | 创建资金账户 |
| | `PUT /api/property/funds/{id}` | 更新账户 |
| | `POST /api/property/funds/{id}/transactions` | 资金收支操作（写余额变动与流水） |
| | `DELETE /api/property/funds/{id}` | 归档（软删）账户 |
| | `GET /api/property/funds/{id}/logs` | 某账户流水分页 |
| | `GET /api/property/logs/funds` | 资金流水总查询（多条件 + 时间范围） |
| 资产 | `GET /api/property/assets/tree` | 资产树 |
| | `GET /api/property/assets/{id}` | 资产详情 |
| | `POST /api/property/assets` | 登记资产 |
| | `PUT /api/property/assets/{id}` | 更新资产 |
| | `POST /api/property/assets/{id}/consume` | 标记消耗 |
| | `POST /api/property/assets/{id}/archive` | 归档资产 |
| | `DELETE /api/property/assets/{id}` | 删除（实际归档） |
| | `GET /api/property/assets/{id}/logs` | 某资产操作记录分页 |
| | `GET /api/property/logs/assets` | 资产操作记录总查询 |
| 预定 | `GET /api/property/reservations` | 预定物品列表（不分页） |
| | `GET /api/property/reservations/{id}` | 预定详情 |
| | `POST /api/property/reservations/images` | 上传预定物品图片 |
| | `POST /api/property/reservations` | 新建预定项 |
| | `PUT /api/property/reservations/{id}` | 更新预定项 |
| | `PUT /api/property/reservations/{id}/status` | 变更预定状态（UNPUBLISHED → RESERVING → PRODUCING → FINAL_PAYMENT → COMPLETED） |
| | `DELETE /api/property/reservations/{id}` | 删除预定项 |
| | `GET /api/property/reservations/{id}/logs` | 预定操作记录分页 |
| 订阅 | `GET /api/property/subscriptions/page` | 订阅分页 |
| | `GET /api/property/subscriptions/summary` | 订阅汇总（总数/生效/即将到期/已过期/未开始/金额统计） |
| | `GET /api/property/subscriptions/{id}` | 订阅详情 |
| | `POST /api/property/subscriptions` | 新建订阅 |
| | `PUT /api/property/subscriptions/{id}` | 更新订阅 |
| | `DELETE /api/property/subscriptions/{id}` | 删除订阅 |

### 4.8 访客、申请单与 NFC

#### 访客 `/api/visitor`（`VisitorController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/visitor/page` | 访客分页（name/phone/openid） |
| GET | `/api/visitor/{id}` | 访客详情 |
| GET | `/api/visitor/openid/{openid}` | `[免登录]` 按 openid 查访客 |
| POST | `/api/visitor/wx-login` | `[免登录]` 直传 openid 登录（仅联调） |
| POST | `/api/visitor/wx-login-code` | `[免登录]` wx.login code + 手机号 code 换真实 openid/手机号 |
| POST | `/api/visitor/complete` | `[免登录]` 按 openid 完善资料（非空才更新） |
| PUT | `/api/visitor/{id}` | 后台更新访客 |
| DELETE | `/api/visitor/{id}` | 后台删除访客 |
| DELETE | `/api/visitor/car` | `[免登录]` 按 openid 清除本人车牌 |
| DELETE | `/api/visitor/{id}/car` | 后台清除指定访客车牌 |

#### 访客申请单 `/api/visit-form`（`VisitFormController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/visit-form` | `[免登录]` 小程序提交申请（默认待审批） |
| PUT | `/api/visit-form/{id}` | `[免登录]` 访客修改自己的待审批申请 |
| POST | `/api/visit-form/{id}/audit` | 被访员工本人或管理员审批（已通过/已拒绝；不可撤销） |
| GET | `/api/visit-form/page` | 后台分页（status/visitorId/visitEmployer） |
| GET | `/api/visit-form/my` | `[免登录]` 按 openid 查我的申请单 |
| GET | `/api/visit-form/{id}` | 详情 |

#### NFC 设备 `/api/nfc-device`（`NfcDeviceController`）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/nfc-device/issue-to-staff` | 保安（role=保安）发放给员工，写 `from_employer` |
| POST | `/api/nfc-device/issue-to-visitor` | 员工发放给名下访客，写 `visitor_id` 与有效期 |
| GET | `/api/nfc-device/page` | 后台分页（sn/status/visitorId/fromEmployer） |
| GET | `/api/nfc-device/my` | 我名下设备分页 |
| GET | `/api/nfc-device/{id}` | 设备详情 |
| POST | `/api/nfc-device` | 新增/注册设备 |
| PUT | `/api/nfc-device/{id}` | 更新设备（状态流转受白名单限制） |
| POST | `/api/nfc-device/{id}/recycle` | 回收（清空访客绑定与有效期；保安可回收任意，员工仅自己名下） |
| POST | `/api/nfc-device/{id}/disable` | 禁用/挂失 |
| DELETE | `/api/nfc-device/{id}` | 删除设备 |
| POST | `/api/nfc-device/verify` | `[免登录]` 终端校验 SN 与有效期，返回 `NfcVerifyCode`（PASS/DEVICE_NOT_FOUND/DEVICE_NOT_ISSUED/DEVICE_RECYCLED/DEVICE_DISABLED/NOT_STARTED/EXPIRED/STATUS_INVALID/STAFF_NOT_FOUND/VISITOR_NOT_FOUND/VISIT_NOT_APPROVED/VISIT_EXPIRED 等） |

设备状态机（`support/NfcDeviceStatus`）：`unissued` 未发放、`issued_to_staff` 员工持有、`issued_to_visitor` 访客持有、`recycled` 已回收、`disabled` 已禁用；禁止通过通用更新接口把已回收/已禁用设备直接改回已发放。

### 4.9 AI 助手 `/api/agent`（`AgentConfigController`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/agent/profile` | 简介：名称、欢迎语、启用状态、模型名、是否已配置 API Key（所有已登录用户可用） |
| GET | `/api/agent/config` | 读取完整配置（仅系统管理员，API Key 脱敏） |
| PUT | `/api/agent/config` | 保存配置（Key 留空或含 `****` 保持原值） |
| POST | `/api/agent/chat` | 对话 + 工具调用：`{ conversationId, message, history, attachments }`，返回回复与待确认预览 |
| GET | `/api/agent/roles/{roleId}/permissions` | 系统管理员读取角色可见子菜单、支持的操作和当前授权 |
| PUT | `/api/agent/roles/{roleId}/permissions` | 系统管理员整体保存授权，如 `[{"route":"inventory","action":"READ"}]`。空数组关闭该角色的全部 AI 业务操作 |
| GET | `/api/agent/previews/{id}` | 查看预览详情（仅创建人） |
| POST | `/api/agent/previews/{id}/confirm` | 确认并逐条执行预览中的变更。有 `imageField` 的卡片可通过 multipart 的 `image` 字段附加图片 |
| POST | `/api/agent/previews/{id}/cancel` | 取消预览 |

### 4.10 待办管理 `/api/todos`（`TodoController`）

已有待办表的环境在升级后端前执行一次 `java-custom/src/main/resources/db/todo_repeat.sql`。新建数据库使用新版 `todo_management.sql` 即可。

新建、编辑、列表与详情均支持 `repeatType`。新建时省略默认一次性，编辑时省略保留原周期。

| repeatType | 日期范围 | 重置时间 |
|---|---|---|
| `ONCE` | 手动指定，可留空 | 不重置 |
| `WEEKLY` | 本周一至周日 | 每周一零点 |
| `MONTHLY` | 本月 1 日至月末 | 每月 1 日零点 |

周期待办以 Java 服务器本地日期为准，忽略提交的起止日期。每日零点和服务启动时只更新已过期的周期待办，将原记录推进至当前周期并重置为 `CREATED`，不生成历史副本，也不重置绑定的项目事务。

> 所有登录用户（管理员/职员）可用；服务层按 `owner_username + owner_user_type` 强制隔离，**仅创建人本人可查看与管理自己的待办**，非创建人访问单条待办统一返回 404「待办不存在」。SQL 需先执行 `project_task_management.sql` 再执行 `todo_management.sql`。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/todos` | 当前登录用户创建的待办列表；可选 `status`（CREATED/PROCESSING/COMPLETED）、`category`、`keyword`（标题/描述/分类）；按更新时间倒序，并附带绑定事务的 `taskName/taskStatus/projectId/projectName` |
| GET | `/api/todos/categories` | 待办分类选项：解析字典 `todo_category`（ARRAY）返回字符串数组 |
| GET | `/api/todos/task-options` | 可绑定的项目事务选项：当前用户可见且所属项目未归档（排除 ARCHIVED），扁平返回 `id/name/projectId/projectName/status/path` |
| GET | `/api/todos/{id}` | 待办详情（仅创建人） |
| POST | `/api/todos` | 新建待办：标题必填（≤200 字），可填描述（≤5000）、状态（默认 CREATED）、分类、图片地址（上传地址或 http(s) 外链）、开始/结束日期（结束不早于开始）、绑定事务 ID（可空）；创建人为当前登录用户 |
| PUT | `/api/todos/{id}` | 更新待办全部字段（含清空绑定事务、图片、日期、分类；仅创建人） |
| PUT | `/api/todos/{id}/status` | 更新状态 `{ "status": "PROCESSING" }`（仅创建人；CREATED 已创建 → PROCESSING 办理中 → COMPLETED 已完结） |
| DELETE | `/api/todos/{id}` | 删除待办（仅创建人） |
| POST | `/api/todos/image` | 上传待办图片（`@RequestPart("file")`，≤5MB，PNG/JPG/GIF），保存到 `public/todo-images/`，返回地址用于 `imageUrl` |

绑定事务校验：事务必须存在、当前用户可见（复用 `ProjectTaskService.getTaskTree` 的可见性规则）、且所属项目不能是 `ARCHIVED`；待办表 `task_id` 外键在事务删除时自动置为 NULL。

### 4.11 测试接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/test` | `[免登录]` 返回 `Hello from java-custom Spring Boot project`（非 ApiResponse 包装） |

---

## 5. 核心功能与业务规则

### 5.1 事务管理与「当前项目」持久化

- **页面**：`/projects`（项目管理）、`/tasks`（事务管理，支持下钻到 `/projects` 跳转 `/tasks?projectId=`）。
- **当前项目字典化**（近期改动）：
  - 当前选中的项目 ID 存在系统字典 `sys_dict`，`dict_key = task_current_project_id`。
  - 接口：`GET /api/projects/current` 读取；`PUT /api/projects/current` 保存（`{ projectId }`）。
  - 服务端逻辑（`ProjectTaskServiceImpl`）：
    - `getCurrentProject`：读取字典 → 解析项目 ID → 项目不存在或 `status = ARCHIVED` 时返回 `null`。
    - `updateCurrentProject`：校验项目存在且非归档；字典项不存在时自动创建（label「事务管理当前项目」，remark 说明用途），已存在则更新 `dict_value`；并发首次插入捕获 `DuplicateKeyException` 后回退为更新。
  - 前端逻辑（`TasksView.vue`）：
    - 初始加载并行取 `projects`、`staffOptions`、`currentProject`（失败忽略），过滤掉 `ARCHIVED` 项目。
    - 选中优先级：路由 `query.projectId`（且属于未归档列表）→ 字典当前项目 → 第一个未归档项目。
    - 选中结果与字典记录不一致时自动调用 `updateCurrentProject` 回写（包括归档项目被过滤后回退的情况）。
    - 项目下拉 `@change` 时先保存到字典再加载事务；页面上「当前项目」不再每次进入或选择后被重置。
- **项目状态**：`ACTIVE` 进行中、`ARCHIVED` 已归档（保留历史事务但事务管理下拉不再显示）、`DISCARDED` 已废弃（可恢复为进行中）。
  - 非 ACTIVE 项目在事务管理页为只读，不能新增/派生事务。
  - 仅管理员可新建项目、改状态、永久删除；永久删除会连同项目下所有事务及参与人一并删除。
- **事务规则**：
  - 状态：`TODO` 待处理、`IN_PROGRESS` 进行中、`COMPLETED` 已完成、`CANCELLED` 已取消。
  - 事务树支持无限层子事务；子事务可挂载到可控制且未完成的父事务（`parentOptions`）；关系为 `CHILD` 子事务或 `BRANCH` 分支。
  - 控制权限：管理员、事务负责人（`ownerStaffId`）或参与人（`participantStaffIds`）可编辑/改状态。
  - 完结前置：所有子事务均 `COMPLETED` 才允许完结。
  - 已归档或废弃项目禁止新增事务。
  - 拓扑图（`TaskTopologyGraph`）基于 `taskTree` 数据展示流程图。

### 5.2 库存管理

- **列表**：`GET /api/inventory` 支持 `keyword`（SKU/商品名/规格/颜色/大小/仓库等 LIKE）与 `warehouse` 精确筛选，按 `updated_at`、`id` 倒序。
- **唯一性**：同一仓库下 `sku` 唯一（表唯一索引 + 业务先查后插 + 捕获 `DuplicateKeyException` 转 400 提示）；编辑时排除自身。
- **新增/编辑**：字段 `sku、productName、spec、color、size、warehouse、warehouseLocation、warehouseKeeper、quantity、remark`；空串统一 `trimToNull`。
- **库存增减（adjust）**：
  - `POST /api/inventory/{id}/adjust`，请求 `{ delta, remark }`：
    - `delta` 不能为 null 或 0；支持范围 DTO 校验 -1,000,000 ~ 1,000,000；正数增加、负数扣减。
    - 扣减后不能小于 0（提示「库存不足，当前库存为 X，无法扣减 Y」）；调整后不能超过 `100_000_000`。
    - 使用 `long` 计算结果防止 int 溢出。
  - **备注**：`remark` 最大 500 字，随本次变动写入流水。
  - **操作人**：Controller 从 `JwtInterceptor.getLoginUsername(request)` 获取当前登录用户名传入 Service，缺省落库 `"system"`。
- **出入库流水（biz_inventory_log）**：
  - 与库存更新在同一 `@Transactional` 事务中写入，保证一致性。
  - 记录：库存 ID、SKU/商品名/规格/颜色/大小/仓库/库位快照、`change_type`（INCREASE/DECREASE）、变动数量（绝对值）、变动前后库存、操作人、备注、时间。
  - **编辑库存时**若数量发生变化，也会写入一条备注为「编辑库存数量」的流水（操作人为当前登录用户）。
  - 查询：`GET /api/inventory/logs` 支持 `inventoryId`、`keyword`（SKU/商品名/仓库/操作人/备注）、`changeType`（仅接受 INCREASE/DECREASE，大小写不敏感，否则 400）；按时间倒序并截断最多 500 条。
  - 前端库存页提供「流水」抽屉展示类型、变动数量、前后库存、操作人、备注、时间。
- **删除**：被商品（`biz_product.inventory_id`）绑定时禁止删除，提示绑定数量；删除前校验存在性。
- **前端**：列表页前端过滤 + 库存调整弹窗（增加/扣减切换、数量 1~1,000,000、调整后库存实时预览、库存不足禁用提交、备注输入）。

### 5.3 商品管理

- 字段：`sku`（唯一）、`name`、`mainImage`、`frontUrl`、`backUrl`、`inventoryId`（可不绑定库存）、`remark`。
- 列表接口返回绑定库存的 SKU/仓库/规格等展示字段，前端搜索支持 SKU/商品名/库存 SKU/仓库。
- 主图上传：`POST /api/products/image`（multipart `file`），保存到 `public/product-images/`，≤5MB，PNG/JPG/GIF，返回 `/public/product-images/...` 地址。
- 库存与商品关联：库存被商品绑定后不能删除；商品删除前需确认。

### 5.4 AI 助手（Agent）

- **模型配置**：`sys_agent_config` 单行记录，可通过「AI 助手配置」页面（仅系统管理员，`AgentAccessService.requireSystemAdmin`）读取/保存；`apiKey` 保存时脱敏回显，留空或含 `****` 表示不修改；Spring AI 自动配置关闭，运行时按配置动态构建 `OpenAiChatModel`（OpenAI 兼容协议）。
- **对话**（`POST /api/agent/chat`）：
  - `AgentChatService` 读取配置构建模型，注入 `AgentTools` 工具集，手动多轮工具调用循环（最大轮数取配置，限制 1~12）；历史消息裁剪至 20 条。
  - 附件由 `AgentAttachmentService` 处理（最多 4 个，单文件 ≤5MB，总计 ≤12MB，支持图片与 xlsx/csv 表格，不落盘）。
  - 仅返回文本回复与本次生成的待确认预览；**查询类工具直接读库返回，变更类工具只生成预览不直接改数据**。
#### 配置角色的 AI 权限

1. 系统管理员（管理员账号且 `sys_admin.role = 0`）进入「角色管理 → 配置菜单」，勾选需要的业务子菜单并保存。菜单及其父级需要启用且可见。
2. 在同一行打开「AI 权限」。按子菜单勾选查询、新增、修改、删除、审批、项目或事务状态、归档、资金增减。勾选列头可以批量设置，点击「保存 AI 权限」后从下次对话和确认操作起生效。
3. 首次未保存时按 `AgentPermissions.DEFAULTS` 兼容原来 9 个子菜单的查询、审批、状态变更和资产归档。新增的授权项默认关闭。取消子菜单会阻止对应 AI 操作，重新开放时原有授权可能恢复。要持续禁用，请清空并保存相应 AI 授权。
4. AI 授权受业务规则限制。职员仍只能在允许的数据范围内办事，机房限管理员或 Leader，员工审批限管理员或同部门 Leader，项目管理和资产归档限系统管理员。允许修改库存包含出入库，允许修改 NFC 包含发放和回收，资金增减单独授权。

例如，给仓管员勾选「库存管理」的查询和修改后，可以输入“查一下 12 号库存，再给它出库 3 件”。核对确认卡片中的 `id`、`delta` 和备注后再点击执行。只需要盘点时勾选查询即可。

#### 工具与执行流程

- Spring AI 通过 `AgentTools` 注册 15 个工具。原有 7 个查询和 5 个批量预览工具保留。访客申请单查询还支持分页、按单号和访客筛选。
- `business_catalog` 按菜单或操作名返回可用的业务接口和参数。`query_business` 查询数据，集合默认每页 20 条，最多 100 条。库存流水底层最多返回最近 500 条。模型会接收工具结果和对话附件，请按业务需要开放查询权限。
- `preview_business` 每次为一条业务操作生成确认卡片。`AgentBusinessCatalog` 声明六个模块允许使用的业务接口，`AgentBusinessService` 绑定参数并校验 DTO。项目及事务状态、资产归档、访客和员工审批仍走专用预览，单批最多 100 条。商品、待办、预定、资产、资金支持在确认卡片中选择图片。
- 预览有效期 15 分钟。只有创建预览的账号和身份可以确认。确认时重新检查菜单和 AI 权限，以条件更新将 `PENDING` 改为 `PROCESSING`，再执行业务逻辑并写回 `EXECUTED` 和逐项结果。取消或过期的预览不能执行。若进程在执行中中断，先核对实际流水和业务记录再决定是否重新发起。
- **前端**：全局 `AgentMascot.vue` 悬浮于所有后台页面（`AdminLayout` 挂载），按 `profile` 决定启用/欢迎语/缺失 API Key 提示；支持快捷提问、附件上传（图片预览）、消息流、预览卡片（前后值对比、`before → after`、确认/取消后显示逐条结果）。`AgentConfigView.vue` 提供配置表单（名称、启用、provider、模型、Base URL、API Key、温度、最大 Token、最大工具轮数、欢迎语、系统提示词）。

### 5.5 态势信息

- 页面 `/situation`（`SituationView.vue`，`defineOptions({ name: 'SituationView' })` 供 KeepAlive 缓存），数据库一级菜单「态势信息」置顶（sort -1）。
- 数据来自 `datacenterApi.sites()` 与 `datacenterApi.servers()`：Mapbox GL 3D 地图渲染带有效经纬度的场地标记（`fill-extrusion` 建筑层、ResizeObserver 自适应、Popup 展示场地信息与服务器在线数）；未定位场地侧栏列出；在线服务器数 = `pingStatus === 'UP'`。
- 使用 `LiquidGlass` 玻璃拟态组件做统计卡片与面板；缺少 `VITE_MAPBOX_ACCESS_TOKEN` 或地图加载失败时显示降级提示。
- 环境变量：`VITE_MAPBOX_ACCESS_TOKEN`、`VITE_MAPBOX_STYLE_URL`、`VITE_MAPBOX_SITUATION_STYLE_URL`（可选，覆盖态势页样式）。

### 5.6 待办管理与字典值类型扩展

**待办管理**（`/todos`，菜单挂在「项目事务管理」下，后端 `TodoController / TodoService`）：
- **数据结构**：`biz_todo`（标题、描述、状态、分类、图片、起止日期、可空 `task_id`、`owner_username + owner_user_type`）。状态固定为三档：`CREATED` 已创建、`PROCESSING` 办理中、`COMPLETED` 已完结（默认 `CREATED`，后端校验非法状态返回 400）。
- **可见性与权限**：创建人为当前登录用户（用户名 + 身份类型）；列表 SQL 条件强制带创建人过滤；详情、更新、状态变更、删除均校验归属，非创建人返回 404「待办不存在」；管理员同样只能看到自己创建的待办。`/api/todos/**` 已在 `JwtInterceptor` 职员白名单放行。
- **绑定事务**：可不绑定（`taskId = null`）；绑定时校验事务存在、当前用户可见（复用事务可见性规则）且项目状态不为 `ARCHIVED`（已归档项目事务不能绑定）；删除事务时通过外键 `ON DELETE SET NULL` 自动解绑；列表/详情附带事务名称、事务状态、项目名称用于展示。
- **图片**：`image_url` 支持两种来源——`POST /api/todos/image` 上传（保存 `public/todo-images/`，≤5MB，PNG/JPG/GIF，宽高 ≤4096，返回 `/public/todo-images/...`）或前端填写外部 `http(s)` 链接；后端校验地址必须为 `/public/...` 或 `http(s)` 链接。
- **日期范围与分类**：起止日期均为可选 `DATE`，结束日期不得早于开始日期；分类为字符串，选项来自字典 `todo_category`（数组）通过 `GET /api/todos/categories` 提供（普通职员无需访问字典管理接口即可读取）。
- **状态可视化**：前端复用 VueFlow 拓扑图体系新增 `TodoTopologyGraph.vue`，按「已创建 / 办理中 / 已完结」三列状态节点绘制流程拓扑，节点展示数量、已绑定事务数量与该状态下的待办条目（标题、分类、日期、绑定事务），位于待办页「状态拓扑图」弹窗并随当前筛选结果联动。

**字典值类型扩展**（支持对象与数组）：
- `sys_dict` 新增 `value_type`（`TEXT`/`OBJECT`/`ARRAY`，默认 `TEXT`），`dict_value` 由 `VARCHAR(255)` 扩为 `TEXT` 以存放 JSON 字符串；`dict_management.sql` 内置旧库迁移存储过程（缺列补 `value_type`、`dict_value` 非 `text` 时转 `TEXT`）。
- 校验规则（`SysDictServiceImpl`）：`TEXT` 保持原逻辑（时间键强制 `TEXT` 且 `HH:mm`）；`ARRAY` 必须是非空 JSON 数组且元素仅文本/数字/布尔，保存为紧凑 JSON；`OBJECT` 必须是非空 JSON 对象，字段值可为简单值或**再嵌套一层对象**（子对象内仅允许简单值，不允许对象/数组），超出层次返回 400。
- 字典管理页（`DictionariesView.vue`）表单支持切换「文本 / 对象 / 数组」：
  - 文本：单行输入；时间类字典自动锁定为文本；
  - 数组：多行列表逐项增删（空项过滤），提交时序列化为 JSON 数组字符串；
  - 对象：键值对逐行编辑，字段可切换「嵌套子对象」再编辑一层子键值；校验重复字段名、空嵌套对象并给出提示；
  - 列表新增「值类型」标签列并等宽字体展示原始 JSON 值；`todo_category`（默认 `["日常工作","采购","招聘","培训","安全检查","其他"]`）可在字典管理页直接按数组类型维护。

### 5.7 其他既有模块要点

- **登录与账号**：登录页支持管理员/职员两种身份（`loginType`），全屏 Mapbox 3D 地图背景（仅允许拖动）；登录写 `login_log`；所有口令 PBKDF2；改密/重置后强制下线。
- **菜单与角色**：菜单表 `sys_menu` 维护层级/路由/组件/图标/显示排序；角色 `sys_role.menu` 存菜单 ID JSON 数组；管理员导航取 `/api/menu/navigation`，职员导航取 `/api/staff/navigation`（按角色过滤启用可见菜单并组树）；admin 角色（id=0）通过 SQL 每次全量授权；leader（id=1）为部门领导角色，额外可访问机房/字典并审批本部门记录；`role="保安"` 的职员可发放 NFC 给员工。
- **机房管理**：服务器按场地归属，支持网络类型 PUBLIC/INTERNAL、IP 校验；服务端口登记；后台每 30s ICMP + TCP 探测；删除场地前检查服务器绑定。
- **员工管理**：
  - 考勤补卡/请假/报销有审批状态 `PENDING/APPROVED/REJECTED`，管理员直接生效，职员提交待审批；leader 仅审批本部门；`APPROVED` 才参与员工状态计算。
  - 员工状态页实时推算当日状态：在批准请假时段内 → 请假；否则比对字典上下班时间分析准点/迟到/早退/下班/未退；无 NFC 打卡按迟到处理。
  - 加班时长由服务端按起止时间计算；考勤表有 `(staff_id, work_date)` 唯一约束。
- **财产管理**：
  - 所有接口仅系统管理员；资产、资金账户、预定、分类、订阅均有操作流水或历史保留。
  - 「删除」资产/资金账户为归档或停用（保留流水）；资金账户交易写 `balance_before/after` 与 `property_fund_log`；资产操作写 `property_asset_log`；预定状态变更写 `property_reservation_log`。
  - 资产预估价值：有子资产的父级按子资产金额递归汇总（只读展示与落库保持一致），子资产新增/改金额/换父级时自动重算祖先并更新；父级编辑时忽略手填的预估价值。
  - 资金账户列表默认脱敏账号（尾号 4 位）；预定物品有 5 档状态流与拓扑图；订阅按日期与配额在前端计算生效/即将到期/已过期状态。
- **访客与 NFC**：
  - 小程序通过微信登录（code2session + 手机号）创建/查询访客；访客提交申请单（默认待审批），被访员工本人或管理员审批；审批通过的申请单车牌会覆盖写入访客记录（只能清除不能修改）；地址/部门等由小程序提交，后台可分页管理并支持敏感信息脱敏显示开关。
  - NFC 设备发放给员工（写 `from_employer`）或访客（写 `visitor_id` 与有效期），回收、禁用、状态流转白名单；终端通过 `/api/nfc-device/verify` 校验 SN/状态/有效期/关联审批单。
  - `/api/visit-form/my`、`/api/visitor/openid/{openid}` 等小程序接口免登录。

---

## 6. 管理后台前端（`vue3-admin`）

### 6.1 路由与页面清单

> 布局统一为 `layouts/AdminLayout.vue`（根路由 `/`，`meta.requiresAuth: true`）；`/login` 独立。带 `listPage: true` 表示使用列表页自适应高度布局（配合 `el-table height="100%"`）。

| 路由 | 名称 | 页面文件 | 主要功能 | 所属菜单 | listPage |
|---|---|---|---|---|---|
| `/` | dashboard | `DashboardView.vue` | 工作台：并发汇总职员、访客、申请单、服务器、资金、资产、项目、NFC、登录日志并展示统计卡片、最近动态与当前角色可见菜单；财产数据无权时降级 | 管理后台 | 否 |
| `/situation` | situation | `SituationView.vue` | 态势信息：Mapbox 3D 地图展示场地/服务器分布、在线统计、玻璃拟态面板 | 态势信息 | 否 |
| `/admins` | admins | `AdminsView.vue` | 管理员账号分页、角色分配、增删改、密码策略校验 | 既有库 | 是 |
| `/staff` | staff | `StaffsView.vue` | 职员分页/新增编辑/删除、可登录开关（loginable）、设置密码、部门/角色/车牌 | 既有库 | 是 |
| `/departments` | departments | `DepartmentsView.vue` | 部门 CRUD、排序、启用状态 | 系统管理 | 是 |
| `/datacenter-servers` | datacenter-servers | `DatacenterServersView.vue` | 服务器列表/表格卡片视图切换、服务端口维护、实时 ping 状态、定时刷新 | 机房管理 | 是 |
| `/datacenter-sites` | datacenter-sites | `DatacenterSitesView.vue` | 场地 CRUD、OpenLayers 地图选点/地址搜索（Nominatim） | 机房管理 | 是 |
| `/visitors` | visitors | `VisitorsView.vue` | 访客分页、脱敏字段展示/详情、编辑、清除车牌 | 访客业务 | 是 |
| `/visit-forms` | visit-forms | `VisitFormsView.vue` | 申请单分页筛选、详情、审批（通过/拒绝） | 访客业务 | 是 |
| `/roles` | roles | `RolesView.vue` | 角色分页 CRUD、菜单权限树勾选保存 | 系统管理 | 是 |
| `/menus` | menus | `MenusView.vue` | 菜单树维护（父级/路由/组件/层级/排序/显示/权限） | 系统管理 | 是 |
| `/login-logs` | login-logs | `LoginLogsView.vue` | 登录日志分页（用户名模糊） | 系统管理 | 是 |
| `/property-assets` | property-assets | `PropertyAssetsView.vue` | 资产树、登记/购入、编辑、消耗、归档、图标上传、操作日志 | 财产管理 | 是 |
| `/property-funds` | property-funds | `PropertyFundsView.vue` | 资金账户分页、收支操作（写流水）、归档、账号脱敏、图标上传 | 财产管理 | 是 |
| `/property-categories` | property-categories | `PropertyCategoriesView.vue` | 资金分类 CRUD、停用（保留历史） | 财产管理 | 是 |
| `/property-logs` | property-logs | `PropertyLogsView.vue` | 资金/资产流水双 Tab 查询（多条件 + 时间范围） | 财产管理 | 是 |
| `/property-reservations` | property-reservations | `PropertyReservationsView.vue` | 预定物品 CRUD、图片上传、5 档状态流转与日志、拓扑图 | 财产管理 | 是 |
| `/property-subscriptions` | property-subscriptions | `PropertySubscriptionsView.vue` | 订阅 CRUD、汇总统计、到期/配额状态 | 财产管理 | 是 |
| `/dictionaries` | dictionaries | `DictionariesView.vue` | 系统字典分页 CRUD（时间键用时间选择器） | 系统管理 | 是 |
| `/nfc-devices` | nfc-devices | `NfcDevicesView.vue` | NFC 设备分页/CRUD、发放给员工/访客、回收、禁用 | 财产管理 | 是 |
| `/attendance-records` | attendance-records | `AttendanceRecordsView.vue` | 考勤补卡分页、补录/编辑/删除、审批 | 员工管理 | 是 |
| `/employee-status` | employee-status | `EmployeeStatusView.vue` | 员工每日状态只读看板（准点/迟到/请假/早退/下班/未退） | 员工管理 | 是 |
| `/leave-records` | leave-records | `LeaveRecordsView.vue` | 请假分页、增删改、审批 | 员工管理 | 是 |
| `/overtime-records` | overtime-records | `OvertimeRecordsView.vue` | 加班分页、增删改（工时展示） | 员工管理 | 是 |
| `/trip-records` | trip-records | `TripRecordsView.vue` | 出差分页、增删改 | 员工管理 | 是 |
| `/fieldwork-records` | fieldwork-records | `FieldworkRecordsView.vue` | 外勤分页、增删改 | 员工管理 | 是 |
| `/reimbursement-records` | reimbursement-records | `ReimbursementRecordsView.vue` | 报销分页、增删改、审批 | 员工管理 | 是 |
| `/projects` | projects | `ProjectsView.vue` | 项目列表、新建、归档/废弃/恢复、永久删除、跳转事务管理 | 项目事务管理 | 是 |
| `/tasks` | tasks | `TasksView.vue` | 事务管理：当前项目选择（字典持久化、过滤归档）、事务树表格、新建/派生/编辑、完结、VueFlow 拓扑图 | 项目事务管理 | 是 |
| `/todos` | todos | `TodosView.vue` | 待办管理（仅创建人可见）：状态筛选/流转（已创建/办理中/已完结）、分类（字典数组）、日期范围、图片上传或外链、可选绑定项目事务、按状态分类的 VueFlow 拓扑图弹窗 | 项目事务管理 | 是 |
| `/inventory` | inventory | `InventoryView.vue` | 库存列表搜索/仓库筛选、增删改、增加/扣减弹窗（备注）、出入库流水抽屉 | 市场管理 | 是 |
| `/products` | products | `ProductsView.vue` | 商品列表、主图上传、绑定库存、增删改 | 市场管理 | 是 |
| `/agent-config` | agent-config | `AgentConfigView.vue` | AI 助手配置（模型、Key 脱敏、提示词、欢迎语、开关） | AI 助手配置 | 是 |
| `/no-menu-access` | no-menu-access | `NoMenuAccessView.vue` | 职员无菜单权限提示页 | — | 否 |
| `/:pathMatch(.*)*` | menu-placeholder | `MenuPlaceholderView.vue` | 菜单已配置但页面未接入时的占位页（COMING SOON） | — | 否 |
| `/login` | login | `LoginView.vue` | 管理员/职员登录页（Mapbox 3D 背景、玻璃拟态卡片） | 独立 | — |

> `HomeView.vue`、`AboutView.vue` 为模板遗留文件，未在路由中注册。

### 6.2 布局、菜单与权限机制

- **布局与外壳（`AdminLayout.vue`）**：
  - 无顶部栏，账户区在侧边栏底部（首字母头像、显示名/用户名、身份「管理/职员账户已登录」、环境标签 `userType`、退出登录）。
  - 侧边栏可收起（`localStorage.admin_sidebar_collapsed` 记忆）；收起后显示可拖动的悬浮球（`localStorage.admin_sidebar_fab_pos` 记忆位置，窗口缩放自动限位；短按/回车/空格展开，拖动移动）。
  - 内容区按路由 meta 添加 `page-content--list`（列表页自适应）与 `page-content--situation`（态势页专用）；`KeepAlive include="SituationView"` 缓存态势页。
  - 全局常驻 `<AgentMascot />`。
  - onMounted 按身份拉取导航菜单：ADMIN 调 `menuApi.navigation()`，STAFF 先 `auth.syncStaffProfile()` 再调 `staffApi.navigation()`，写入 `auth.menus` 与 `localStorage.admin_menus`。
- **动态菜单**：侧边栏完全由后端返回的菜单树渲染（`NavigationTree` → `NavigationTreeNodes`，节点字段 `id/name/icon/path/children`，有 children 渲染子菜单，否则渲染菜单项）。
- **路由守卫**：
  - 未登录访问需要认证的页面 → 跳 `/login?redirect=...`；已登录访问 `/login` → 按身份跳工作台或第一个职员菜单。
  - STAFF 职员：根据 `localStorage.admin_menus` 递归展平的 path 集合做拦截，访问不在菜单内的路径重定向到第一个菜单或 `/no-menu-access`。
  - ADMIN：不做菜单级拦截（任意已注册路由可直接访问）；未注册路径命中 `MenuPlaceholderView`。
- **按钮级权限**：前端按身份判断——`auth.userType === 'ADMIN'`、`auth.canAudit`（管理员或 `role === '1'` leader）、任务 `canControl(task)`（管理员/负责人/参与人）等。`sys_menu.permission` 目前未被前端使用。
- **菜单 path 与路由 path 必须字符串一致**：配置错误会落入占位页。

### 6.3 公共组件（9 个）

| 组件 | 作用 |
|---|---|
| `NavigationTree.vue` / `NavigationTreeNodes.vue` | 递归渲染后端菜单树为 `el-menu` |
| `AgentMascot.vue` | 全局 AI 助手悬浮组件：快捷提问、多轮对话、附件（图片/表格，≤4 个、单个 5MB）、预览卡片确认/取消、结果展示、跳转配置页 |
| `LiquidGlass.vue` | 玻璃拟态容器，封装 `liquid-glass-js` 的 `<liquid-glass>` 自定义元素（vite 已将 `liquid-*` 配置为 `isCustomElement`） |
| `TaskTopologyGraph.vue` | 基于 `@xyflow/vue`（VueFlow）渲染事务树拓扑图：节点含名称/状态/负责人/日期/关系类型，边区分「分支/子事务」，只读展示 |
| `TodoTopologyGraph.vue` | 基于 VueFlow 的待办状态拓扑图：按「已创建 / 办理中 / 已完结」三列状态节点展示数量、已绑定事务数与待办摘要（标题/分类/日期/绑定事务），节点间箭头连接，随筛选结果联动 |
| `ReservationTopologyGraph.vue` | 按 5 个预定状态展示节点、条数、金额汇总与明细的 VueFlow 图 |
| `DatacenterServerServices.vue` | 服务器已登记服务列表（UP/DOWN/UNKNOWN、延迟、添加/编辑/删除事件） |
| `SiteLocationPicker.vue` | OpenLayers 地图选点弹窗（OSM 底图、点击选点、坐标 6 位小数、Nominatim 地址搜索/逆地理编码，9s 超时） |

### 6.4 前端请求与状态管理

- `src/api/http.js`：axios 实例，`baseURL = import.meta.env.VITE_API_BASE_URL || ''`，超时 15s；请求自动带 `Authorization: Bearer ${localStorage.admin_token}`；响应拦截：若 body 含数字 `code`，`code !== 200` reject(message)，成功直接返回 `body.data`；401 清除 7 个 `admin_*` 本地存储键并跳 `/login`。
- `src/api/index.js`：18 个 API 模块，按后端路径前缀分组：
  - `authApi`、`adminApi`（`/api/admin`）；`loginLogApi`（`/api/login-log`）
  - `staffApi`（`/api/staff`）；`roleApi`（`/api/role`）；`menuApi`（`/api/menu`）；`departmentApi`（`/api/department`）；`dictApi`（`/api/dict`）
  - `projectTaskApi`（`/api/projects`、`/api/tasks`）
  - `todoApi`（`/api/todos`：列表、分类、事务选项、详情、增删改、状态更新、图片上传）
  - `datacenterApi`（`/api/datacenter`）
  - `visitFormApi`（`/api/visit-form`）；`visitorApi`（`/api/visitor`）
  - `nfcDeviceApi`（`/api/nfc-device`）
  - `employeeApi`（`/api/employee`）
  - `propertyApi`（`/api/property`）
  - `inventoryApi`（`/api/inventory`）；`productApi`（`/api/products`）
  - `agentApi`（`/api/agent`）
- `src/stores/auth.js`（Pinia）：
  - 本地存储键：`admin_token`、`admin_username`、`admin_display_name`、`admin_user_type`、`admin_user_id`、`admin_role`、`admin_menus`
  - `userType`: `ADMIN` / `STAFF`；`userId`、`role` 仅职员写入
  - `canAudit`：`ADMIN` 或 `role === '1'`（leader）
  - 动作：`login(credentials, userType)`、`logout()`、`syncStaffProfile()`（`staffApi.me()` 回填 role）、`setMenus()`、`clearSession()`
- 环境变量（`vue3-admin`）：
  - `.env.example`：`VITE_MAPBOX_ACCESS_TOKEN`、`VITE_MAPBOX_STYLE_URL`
  - `.env.local`（已忽略）：实际 Mapbox token，勿提交
  - 代码另用：`VITE_API_BASE_URL`、`VITE_MAPBOX_SITUATION_STYLE_URL`
- 构建配置（`vite.config.js`）：端口 5173、自动打开；代理 `/api` 与 `/public` → `http://localhost:8080`；自定义元素放行 `liquid-*`；别名 `@` → `src`。
- 依赖：`vue 3.5`、`vue-router 4.5`、`pinia 3`、`element-plus 2.14`、`axios`、`@xyflow/vue`、`mapbox-gl 3.37`、`ol 10.11`、`@ozcanyldzhn/liquid-glass-js`；开发依赖 `vite 7`、`@vitejs/plugin-vue 6`。无 lint/test 脚本。

### 6.5 全局样式与布局改造要点（`assets/main.css`）

- `:root` 设计令牌（主色 `--blue: #4f6ef7`、`--sidebar: #0e1629`、圆角 16px 等），覆盖大量 Element Plus CSS 变量；全局滚动条美化。
- 应用壳：`.admin-shell` 固定 100vh；`.sidebar` 深色渐变、菜单区独立滚动 `.sidebar-nav`、底部账号区 `.sidebar-account`、折叠按钮 `.sidebar-collapse-btn`、悬浮球 `.sidebar-fab`。
- 列表页布局（`.page-content--list`）：页面标题、统计区、工具栏、卡片、表格、分页按视口高度弹性分配，`el-table` 内部滚动；配合各列表页 `el-table height="100%"` 与路由 `meta.listPage`。
- 玻璃质感卡片/面板体系；登录页与态势页专用样式；响应式断点（1000px、720px）。

---

## 7. 其他端现状

### 7.1 `wx-uniapp` 访客小程序

| 页面 | 功能 | 后端接口 |
|---|---|---|
| `pages/apply/index`（来访申请 Tab） | 填写并提交来访申请（手机号/身份证/车牌/来访事务/时间/受访人等，前端校验） | `POST /api/visit-form` |
| `pages/mine/index`（我的 Tab） | 微信手机号授权登录（`uni.login` + `getPhoneNumber` code）并展示访客资料 | `POST /api/visitor/wx-login-code` |
| `pages/apply/list` | 我的申请列表（目前仅本地 storage，无真实接口） | — |
| `pages/apply/detail` | 申请详情（本地/参数数据） | — |
| `pages/mine/car` | 录入/校验/本地保存车牌号 | — |
| `pages/help/help` | 静态帮助说明与版本号 | — |

- 请求封装 `src/utils/request.js`（`uni.request`，统一处理后端 `{code,msg,data}`）；API 基址 `VITE_API_BASE_URL`（默认 `http://localhost:8080/api`）；`utils/storage.js` 前缀 `visitor_`；`utils/validate.js` 手机号/身份证/车牌/时间；`config/index.js` 状态枚举 `APPLY_STATUS`（PENDING 0 / PASSED 1 / REJECTED 2 / FINISHED 3）与主题色、`PAGE_SIZE=10`。
- 状态标签组件 `components/vi-status-tag/vi-status-tag.vue`（easycom `vi-*`）。

### 7.2 `rn-apps` 员工端（React Native）

- 技术栈：RN 0.81 + React 19 + React Navigation 7（Stack + Bottom Tabs）+ Redux 5 + `react-native-mmkv`；使用 `react-native-svg`、`react-native-screens`、`react-native-safe-area-context`、`@react-native-community/geolocation`、`react-native-push-notification`、`@react-native-community/push-notification-ios`、`react-native-permissions`、`@react-native-camera-roll/camera-roll` 等；JavaScript + ESLint + Jest。
- 平台范围：仅保留 Android / iOS 原生端；已移除 H5/Web 支持（删除 `index.html`、`index.web.js`、`vite.config.mjs`、`web-stubs/`、`public/favicon.png`，移除 `react-dom`、`react-native-web`、`vite`、`@vitejs/plugin-react` 依赖与 `npm run web` 脚本）。
- 入口与导航：
  - `App.js`（Redux Provider + ThemeProvider + AppNavigator）；`app/navigation/AppNavigator.js` 用 Stack 管理 `SplashPage`、`LoginPage`、`MainTabs`、`SettingsPage`、`ChatRoomPage`、`SystemNoticePage`，状态栏按 Tab 路由切换深/浅内容。
  - Android：`@react-navigation/bottom-tabs` 自定义白底底栏 + `app/components/widget/TabIcon.js`（SVG 图标 + 文字标签，底部安全区适配，键盘弹出隐藏），5 个 Tab：事务 / 考勤 / 财账 / 聊天 / 我的。
  - iOS：`app/navigation/IosNativeMainTabs.ios.js` 使用 `react-native-bottom-tabs` + `@bottom-tabs/react-navigation` 的 `createNativeBottomTabNavigator`，底层为系统原生 `UITabBarController` / SwiftUI `TabView`，图标为 `app/assets/tab-icons/*.png`（`tabBarIconRenderingMode: 'original'` 保留原双色），并通过 `useBottomTabBarHeight()` 给页面预留底部高度；`IosNativeMainTabs.js` 为非 iOS 占位。iOS 26 Liquid Glass 需使用 Xcode 26 / iOS 26 SDK 构建，旧系统呈现对应版本的系统原生材质。
- 接口与服务器配置：
  - 默认服务器地址在 `app.json` 的 `defaultServerUrl`（当前 `http://192.168.5.47:8080`）；`app/utils/serverUrl.js` 负责地址校验与规范化；`app/utils/storage.js` 用 MMKV 保存 token、职员用户名（`token` / `staff_username`）及自定义服务器地址（`server_url`）。
  - `app/utils/request.js`：axios 实例，15s 超时、自动带 `Authorization: Bearer <token>`、业务/网络错误统一提示；请求前后校验 baseURL，切换服务器后旧请求提示「服务器已切换」；登录页「接口设置」与「我的」页入口进入 `SettingsPage`，保存新地址时清除旧服务登录凭证并回到登录页。
  - `app/api/index.js` 封装：`staffApi`（`/api/staff/login`、`/api/staff/me`、`/api/staff/logout`）、`messageApi`（`/api/messages/pull`、`/api/messages/page`、`/api/messages/unread-count`、`/api/messages/{receiverId}/read`、`/api/messages/read-all`）、`chatApi`（`/api/chat/contacts`、`/api/chat/conversations`、会话消息拉取/发送）、`todoApi`（`/api/todos` 增删改查）、`projectApi`（当前项目、项目事务列表/新建/状态/详情树、职员选项）、`employeeApi`（考勤/请假/加班/出差分页与新增、`/api/employee/attendance/punch` 打卡）、`propertyApi`（资金账户/分类选项/资金流水/资金记账、资产树/资产流水/新建资产）。
- 页面功能：
  - `SplashPage`：启动后按本地 token 跳转主界面或登录页；`LoginPage`：职员账号密码登录，成功后播放 `LoginSuccessOverlay` 过渡动画进入 `MainTabs`，页面下方展示并进入「接口设置」。
  - `TaskPage`（事务）：顶部概览 + 待办 / 事务分组；待办对接 `/api/todos` 支持新建、开始办理、完成、重新打开、删除；事务依赖当前项目（`GET /api/projects/current`，后台未选择当前项目时提示先在后台/Web 端选择），对接 `/api/projects/{id}/tasks` 支持新建、派生、更新状态、查看详情树。
  - `AttendancePage`（考勤）：考勤 / 加班 / 出差 / 请假分页展示与申请（补卡、加班、出差、请假），支持上下班打卡；打卡时申请定位权限并携带经纬度（Android 由 `PermissionsAndroid` 统一申请，iOS 走系统定位授权）。
  - `FinancePage`（财账）：资金账户与资金流水、新建资金账户、资金增加/扣减记账；资产树、资产操作流水、新建资产。
  - `ChatPage` / `ChatRoomPage`（聊天）：联系人、会话列表、发起会话与未读统计；会话页为独立 Stack 页面（不显示底部导航），支持拉取最新消息、增量拉取与发送消息。
  - `SystemNoticePage`（系统通知）：系统消息分页、未读数、单条已读与全部已读，支持实时刷新；独立 Stack 页面，不显示底部导航。
  - `MyPage`（我的）：展示 `/api/staff/me` 职员信息（部门、手机号、车牌等，身份证脱敏）、进入「接口设置」、退出登录（清理本地 token/用户名并回到登录页）。
  - 未挂载页面：`app/components/contacts/ContactsPage.js`、`app/components/news/FactoryNewsPage.js` 为遗留占位组件，当前导航未引用。
- 实时消息与本地通知：
  - `app/utils/realtime.js` 连接 `ws(s)://<server>/ws/messages?token=...`，断线自动重连、App 回到前台自动重连，`onRealtimeMessage` 供页面订阅；`ChatPage` / `ChatRoomPage` / `SystemNoticePage` 在 WebSocket 不可用时用轮询兜底。
  - `app/utils/messageCenter.js` 启动及回前台时增量拉取 `/api/messages/pull`（游标按服务器 + 职员保存在 MMKV，默认服务器沿用旧 `last_receiver_id_<username>`），新消息经 `NotificationHelper` 发送本地通知；Android 13+ 申请通知权限。
- 构建、测试与 iOS 云端打包：
  - 本地开发：`cd rn-apps && npm install --legacy-peer-deps`；Android `npm run android`（或 `npm start` 后无线调试：`adb connect <手机IP>:<端口>`，并 `adb reverse tcp:8081 tcp:8081`）；iOS `npm run ios` 需 macOS + Xcode 26，Windows 本机无法构建。测试/检查：`npm test`（Jest：`__tests__/App.test.tsx` 与 `__tests__/ServerSettings.test.js`）、`npm run lint`。
  - iOS 云端打包：`.github/workflows/ios-ipa.yml` 在 GitHub Actions `macos-15-intel` Runner 上执行：稀疏检出 `rn-apps` → `Select Xcode 26`（优先选择预装 Xcode 26.x；Runner 默认 Xcode 16.4 仅带 iOS 18 SDK，无法启用 iOS 26 Liquid Glass）→ `npm ci --legacy-peer-deps` → `pod install` → `xcodebuild clean archive`（`CODE_SIGNING_ALLOWED=NO` 未签名）→ 打包 `nativeApp-unsigned.ipa` → 上传 artifact `nativeApp-ipa-unsigned`（保留 14 天）。推送到 `master` / `main` 且改动涉及 `rn-apps/**` 或工作流文件时自动触发，也可在 Actions 页面手动 `workflow_dispatch`；未签名 IPA 需自行签名/侧载安装。

### 7.3 与旧版《开发文档 V3.0》的主要差异

- 旧文档设想的「Express.js 轻量后端」未入库；移动端与后台统一对接 `java-custom`，RN 端已实现登录、事务/待办、考勤、财账、聊天/通知等页面并支持在 App 内配置接口服务器地址。
- 小程序端目前仅「提交来访申请」「微信登录/资料」真实对接 Java 后端，其余申请列表/详情/车牌为本地占位。
- 管理后台实际实现的模块多于旧文档：态势信息、AI 助手、机房管理、财产管理、员工管理、项目事务、库存/商品、字典管理等均已有独立页面与接口。
- 旧文档中 NFC 硬件蓝牙连接仍规划在员工 RN APP，后端已具备 NFC 设备发放/回收/禁用/终端校验接口，可支撑后续 RN 端接入。

---

## 8. 开发约定与新增功能 Checklist

### 8.1 新增一个业务模块的推荐步骤

1. **数据库**：在 `java-custom/src/main/resources/db/` 新增（或修改）幂等 SQL：
   - `CREATE TABLE IF NOT EXISTS ...`（InnoDB / utf8mb4 / `utf8mb4_0900_ai_ci`，表与字段写 COMMENT，按需加唯一键/外键/索引）
   - 菜单：先 `INSERT ... SELECT ... WHERE NOT EXISTS` 建一级/二级菜单，再 `UPDATE` 修正 `parent_id/name/path/component/icon/menu_level/sort_order`，最后重算 `admin` 角色的 `menu` 字段
   - 字典默认值：`INSERT ... WHERE NOT EXISTS`
2. **后端**：
   - `entity` + `mapper`（继承 `BaseMapper<T>`）+ `dto`（校验注解）+ `service`/`service/impl`（业务校验、事务、`BusinessException`）+ `controller`（`ApiResponse` 包装、`@Tag`/`@Operation`）
   - 若允许职员访问：在 `JwtInterceptor.isStaffEndpointAllowed` 增加放行规则，并在 Controller/Service 做身份/角色校验；注意 leader 限制仅在 `/api/datacenter`、`/api/dict` 路径上自动生效
   - 若含上传文件：参照 `ProductImageService` 校验大小/魔数/尺寸，保存到 `public` 下并返回 `/public/...` 地址
   - 写操作尽量 `@Transactional`，库存/流水、主记录/日志成对写入
   - 列表唯一性/外键约束：先业务校验，再捕 `DuplicateKeyException` 转换友好提示
3. **前端**：
   - `src/api/index.js` 增加模块函数（`http.js` 已自动解包 `data` 并处理 401）
   - `src/views/*.vue` 新建页面；`src/router/index.js` 增加路由（业务列表页加 `meta: { title, listPage: true }`；列表页表格 `height="100%"`；需要缓存的页面加 `defineOptions({ name })` 并在 `AdminLayout` 的 `KeepAlive include` 中登记）
   - 菜单 `path` 必须与路由 `path` 一致，`component` 写 `views/XxxView.vue`
   - 执行 SQL 后：在「菜单管理」确认菜单层级/排序，在「角色管理」为职员角色授权菜单（admin 自动全量）
4. **验证**：
   - 后端 `mvn -s settings.xml -Dmaven.repo.local=repo compile`（或直接启动）
   - 前端 `cd vue3-admin && npm run build` / dev 联调
   - Swagger 检查接口与参数；按不同身份（ADMIN / leader / 普通职员）回归权限

### 8.2 重要业务约定速查

| 主题 | 约定 |
|---|---|
| 项目状态 | `ACTIVE` 进行中 / `ARCHIVED` 已归档 / `DISCARDED` 已废弃；事务管理只展示未归档项目（`ARCHIVED` 过滤），只读项目不可新增事务 |
| 事务状态 | `TODO` / `IN_PROGRESS` / `COMPLETED` / `CANCELLED`；所有子事务完成后才能完结 |
| 当前项目 | `sys_dict.task_current_project_id`，GET/PUT `/api/projects/current`，归档项目拒绝保存 |
| 库存调整 | `delta` 正增负减、非 0；库存下限 0、上限 100,000,000；可带 `remark`（≤500 字）；每次变动写流水并记录操作人 |
| 库存流水 | 类型 `INCREASE`/`DECREASE`；查询最多 500 条；`operator` 来自 `JwtInterceptor.getLoginUsername`，缺省 `system` |
| SKU 唯一 | 库存：`(sku, warehouse)` 唯一；商品：`sku` 唯一；错误提示转为 400 |
| 归档/删除 | 资产、资金账户删除为归档/停用；商品绑定库存期间禁止删除库存；项目删除为永久删除（连同事务） |
| 字典 | `work_start_time`、`work_end_time`（HH:mm 校验/补零）、`task_current_project_id`（自动维护） |
| 上传 | 仅 PNG/JPG/GIF，≤5MB，宽高 ≤4096；返回 `/public/...`；访问前缀经 Vite 代理 |
| 响应 | 业务错误使用 `BusinessException(code, msg)`；成功提示语放在 `ApiResponse.success("提示", data)` |
| 人员角色 | 管理员 `sys_admin`；职员 `sys_staff`（`role="1"` leader、`role="保安"` 可发员工 NFC）；`sys_role.menu` 控制职员可见菜单 |
| 员工审批 | 状态 `PENDING/APPROVED/REJECTED`；管理员直接生效/可审批，职员提交待审批，leader 仅本部门；`APPROVED` 参与员工状态推算 |
| 资金/资产 | 财产接口全部系统管理员；资金流水记录前后余额；资产操作记录前后值/状态与操作人 |
| 预定状态 | `UNPUBLISHED → RESERVING → PRODUCING → FINAL_PAYMENT → COMPLETED`，每次变更写日志 |
| NFC 状态 | `unissued` / `issued_to_staff` / `issued_to_visitor` / `recycled` / `disabled`，状态流转有白名单 |
| AI 助手 | 配置/模型运行时从 `sys_agent_config` 读取；变更类操作只生成预览，确认后才执行；配置接口仅系统管理员 |
| 待办管理 | 状态 `CREATED` 已创建 / `PROCESSING` 办理中 / `COMPLETED` 已完结；仅创建人本人可见可管（列表强制按 owner 过滤，非创建人访问返回 404）；可不绑定事务，绑定时校验事务可见且项目未归档；图片支持 `/public/todo-images/` 上传或 http(s) 外链；分类取字典 `todo_category`（ARRAY） |
| 字典值类型 | `value_type`：`TEXT` 文本 / `OBJECT` 对象（可嵌套一层对象）/ `ARRAY` 数组（元素仅简单值）；时间类字典仅 `TEXT` 且 HH:mm；`OBJECT`/`ARRAY` 存紧凑 JSON 字符串（`dict_value` 为 TEXT） |

### 8.3 已知问题与待办（供排查/后续迭代参考）

1. **缺少建表 SQL 的基础表**：`sys_admin`、`sys_staff`、`sys_role`、`login_log`、`visitor_apply`、`visit_form`、`nfc_device` 依赖既有库；新环境部署需补齐基础表与初始管理员/角色数据。
2. **SQL 幂等但存在排序冲突**：「财产管理」与「项目事务管理」L1 均为 `sort_order=10`；「预定管理」「NFC 管理」在财产管理下均为 5；`sys_department.sql` 中部门管理 `parent_id` 硬编码为 1（假定「系统管理」id=1）。
3. **前端菜单/权限**：`sys_menu.permission`、`keep_alive` 字段未被前端消费（KeepAlive 固定缓存 `SituationView`）；ADMIN 角色没有路由级白名单，任意已注册路由可直接访问；菜单 path 与路由 path 不一致会显示占位页。
4. **AI 配置默认值**：`sys_agent_config` 默认 api_key 为空；需在「AI 助手配置」页填写可用 Key 后前端浮窗才可对话（`hasApiKey=false` 时输入禁用并提示去配置）。
5. **地图 Token**：`vue3-admin/.env.local` 含 Mapbox token，已被 `.gitignore` 忽略；`.env.example` 未列出 `VITE_API_BASE_URL`、`VITE_MAPBOX_SITUATION_STYLE_URL`，新环境需自行配置。
6. **旧模板文件**：`HomeView.vue`、`AboutView.vue`、`stores/counter.js` 未使用；`components/NavigationTree*` 依赖后端菜单字段不可随意改名。
7. **移动端**：`rn-apps` 已接入 `java-custom`（默认服务器地址在 `app.json.defaultServerUrl`，App 内可在「接口设置」修改；已移除 H5/Web 支持）；iOS 云端打包产物为未签名 IPA，安装前需自行签名/侧载，且 iOS 26 原生玻璃效果依赖工作流的 Xcode 26 选择步骤；`wx-uniapp` 申请列表/详情/车牌仍为本地占位，未对接真实接口。
8. **历史库兼容**：`biz_inventory_log` 旧库需手工 `ALTER TABLE ... ADD COLUMN remark`；`sys_dict` 旧库需重新执行 `dict_management.sql`（自动补 `value_type` 并将 `dict_value` 扩为 TEXT，同时写入 `todo_category`）；新增的 `biz_todo.task_id` 外键依赖 `project_task` 表，需先执行 `project_task_management.sql` 再执行 `todo_management.sql`；多个 SQL 脚本内含旧库补列/清理存储过程（资产/预定/考勤/机房经纬度/资金流水字段），执行后可自动修正旧表结构。
9. **编码/换行**：仓库部分 Java/SQL 文件为 LF、部分前端文件提示 CRLF 转换警告（Git `core.autocrlf` 相关），提交时注意不要产生无意义的整文件换行变更。
