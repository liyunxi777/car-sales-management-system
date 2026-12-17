# CLAUDE.md

本文件为 Claude Code 在本仓库工作时的指导文档。**进行任何修改（代码 / 文档 / 配置 / SQL）前，都必须先阅读本文件与 `docs/汽车销售管理系统-需求文档.md`。**

---

## 一、项目画像

### 1.1 项目定位

**汽车销售管理系统**：面向传统汽车 4S 店日常经营的 B/S 管理系统，替代手工 Excel 管理，覆盖「车辆档案 → 新车入库 → 客户跟进 → 销售开单 → 订单审核 → 收款确认 → 合同登记 → 售后回访 → 数据统计」的整车销售全流程。单店规模，支持约 50 人并发。

### 1.2 技术栈（基线）

| 层 | 选型 | 说明 |
| --- | --- | --- |
| 后端框架 | Spring Boot 2.7.18（JDK 17） | 单体应用；2.7.x 官方支持 Java 8–21，本项目统一 JDK 17 |
| 持久层 | MyBatis-Plus | Mapper XML 写复杂 SQL，简单 CRUD 用 MP 内置方法 |
| 数据库 | MySQL 8.0 | 库名 `car_sales`，字符集 `utf8mb4` |
| 连接池 | HikariCP | Spring Boot 默认，不引入 Druid |
| 认证鉴权 | JWT（jjwt 0.11.5）+ 自定义拦截器 + `@RequireRole`；BCrypt 用 `spring-security-crypto` | 不引入 Spring Security 过滤链/自动配置，保持轻量 |
| 接口风格 | RESTful API + 订单状态命令 | CRUD 用资源 + HTTP 方法；状态流转用 `POST /api/sales-orders/{id}/{action}` |
| 参数校验 | spring-boot-starter-validation（JSR-303） | DTO 上注解校验 |
| 报表导出 | FastExcel（`cn.idev.excel:fastexcel`，EasyExcel 官方继任者） | 导出 .xlsx；`com.alibaba:easyexcel` 全版本已在阿里云/中央仓库不可下载（404），改用同团队维护的 FastExcel，API 兼容（包名 `com.alibaba.excel` → `cn.idev.excel`） |
| 图片上传 | 本地磁盘存储 + 静态资源映射 | 路径配置化，预留 OSS 扩展 |
| 实时消息 | Spring WebSocket（`spring-boot-starter-websocket`，原生 `WebSocketHandler`） | 站内消息实时推送；JWT 握手鉴权；消息落库 + 离线补偿；不引入 STOMP/SockJS，保持轻量 |
| 前端 | Vue3 + Element Plus + Vite + Axios + Pinia + ECharts | 前后端分离的 SPA，前端通过 `/api` 调用后端；WebSocket 用于实时消息接收 |
| 代码简化 | Lombok（可选） | `@Data` / `@Slf4j` / `@RequiredArgsConstructor` |
| 测试 | JUnit 5 + Mockito | Service 层状态机、金额、权限必须有测试 |
| 构建 | Maven（后端）/ npm（前端） | |

> 技术选型一经确定不得随意更换第三方库；确需引入新依赖，先说明理由。
>
> 本机 Maven 使用 JDK 17；IDE Project SDK 也设为 17，不要用 PATH 上的 JDK 23 运行 Spring Boot 2.7。

### 1.3 目录结构（规划）

```
end/
├── CLAUDE.md                     # 本文件
├── docs/                         # 需求/设计文档
│   └── 汽车销售管理系统-需求文档.md
├── sql/                          # 脚本（按序执行）：schema.sql 建表 → dict.sql 编码字典 → init.sql 基础数据
├── car-sales-server/             # 后端 SpringBoot 工程
│   └── src/main/java/com/carsales/
│       ├── common/               # 统一返回、异常、常量、枚举、工具类、converter（Entity→VO）
│       ├── config/               # 配置类（拦截器、跨域、静态资源、MyBatis）
│       ├── annotation/           # 自定义注解（@RequireRole 等）
│       ├── interceptor/          # 登录/权限拦截器
│       ├── websocket/            # WebSocket 配置、握手鉴权、连接管理、推送服务
│       ├── entity/               # 数据库实体
│       ├── dto/                  # 入参对象（XxxQuery / XxxForm / XxxDTO）
│       ├── vo/                   # 出参对象（XxxVO）
│       ├── mapper/               # MyBatis Mapper 接口
│       ├── service/              # 业务接口
│       │   └── impl/             # 业务实现
│       └── controller/           # REST 控制器
│   └── src/main/resources/
│       ├── mapper/               # Mapper XML
│       ├── application.yml       # 主配置
│       └── application-dev.yml   # 环境配置
└── car-sales-web/                # 前端 Vue3 工程（骨架已初始化，业务页面待开发）
    ├── .env.development          # 开发环境变量（VITE_PROXY_TARGET 指向后端 18080）
    ├── .env.production           # 生产环境变量
    ├── vite.config.js            # 代理 /api、/ws、/files；@ → src 别名
    ├── eslint.config.js          # 扁平配置（eslint 10 + eslint-plugin-vue + prettier）
    └── src/
        ├── api/                  # 接口封装（按模块分文件）：auth / dict / message / exportTask
        ├── assets/styles/        # variables.scss 变量、index.scss 全局样式与列表页公共类
        ├── components/           # 公共组件：ListState（列表三态）、FromMsgBar（来自消息提示条）
        ├── composables/          # 组合式函数：useDict（字典）、usePagination（分页列表）、useLogout（退出）
        ├── layout/               # 主布局：index.vue + components/（SidebarMenu、SidebarItem、MessageBell）
        ├── views/                # 页面（按模块分目录）：login、system/employee（员工管理）、
                                  # error/403|404、common/NotImplemented（未开发模块的占位页）
        ├── router/               # routes.js（路由表 + 3.2 权限矩阵）、index.js（守卫）
        ├── store/                # Pinia：user（登录态/角色）、message（未读数/推送）、dict（字典缓存）
        ├── websocket/            # WebSocket 客户端封装（连接、心跳、指数退避重连、401 关闭）
        └── utils/                # request.js（axios 封装）、auth.js、constants.js、permission.js、
                                  # validate.js（校验规则）、ui.js（确认/下载）、index.js（金额/日期）
```

### 1.4 角色与权限（速查）

四种角色：`ADMIN`（系统管理员）、`SALES`（销售顾问）、`STOCK`（库存管理员）、`FINANCE`（财务人员）。

- 完整权限矩阵见需求文档 3.2 节，**开发任何接口前必须核对矩阵**；
- 数据范围：`ADMIN` 全部；`SALES` 本人客户/跟进/订单/合同/回访；`FINANCE` 订单/合同/客户/跟进/回访只读 + 订单收款确认；`STOCK` 车辆/库存增改查 + 客户只读；
- 管理员专属：员工管理、品牌/车型维护、订单审核、取消「已审核」订单；
- 财务专属：订单收款确认、合同核对；
- 库存管理员：车辆档案维护、新车入库、库存预警处理（管理员也可入库）；
- 统计与导出：`ADMIN` 全部报表 + 导出；`FINANCE` 销售/财务统计（可导出销售统计）；`STOCK` 库存统计（可导出库存统计）；`SALES` 不开放统计面板；
- 站内消息：四类角色均可接收，范围按需求文档 5.11.1 事件表 —— 销售顾问仅本人客户/订单相关，管理员收全部 + 库存预警，库存管理员收库存预警，财务收本人待办相关；
- 本期不实现公共客户池；客户归属默认本人，管理员可调整。

### 1.5 当前进度

> 状态基准：2026-11-30（一期模块已实现并完成端到端联调）。✅ 表示「该层已实现并联调跑通」；遗留缺口单列，避免勾选掩盖问题。

**已完成（产物层面）**

- ✅ 需求文档 v1.4 定稿：FR-1.x～FR-11.x、Q1–Q14 决策、6.4.1/6.5 全量编码字典、第 12 章里程碑。
- ✅ 数据库设计：`sql/schema.sql`（16 张业务表）+ `sql/dict.sql`（26 个字典头 / 106 条字典项）+ `sql/init.sql`（基础数据），MySQL 8.0 实测通过。
- ✅ 后端工程骨架：`car-sales-server`（Spring Boot 2.7.18 / JDK 17），统一返回/异常、枚举、JWT 工具、登录与角色拦截器、MyBatis-Plus 分页与自动填充、全局 `/api` 前缀；日志显示启动成功（18080），骨架测试 2/2 通过。
- ✅ 一期认证登录：`AuthController` + `AuthService`（登录/当前用户/改密/续签/退出），落地 FR-1.1~FR-1.5；含连续失败锁定（5 次锁 10 分钟）、强制改密拦截、改密递增 `token_version`。单测 `AuthServiceImplTest` 16 项覆盖成功/账号不存在/密码错误/达阈值锁定/锁定拒绝/停用拒绝/改密三分支/续签/当前用户，全绿。契约见 `docs/api/01-认证登录-接口契约.md`。
- ✅ 编码字典接口：`DictController` + `DictService`（`GET /api/dicts/{dictCode}`，需登录），前端 `useDict`/dict store 已对接。契约见 `docs/api/02-编码字典-接口契约.md`。
- ✅ 一期员工管理：`EmployeeController` + `EmployeeService`（分页/详情/新增/改资料/改状态角色/重置密码），落地 FR-9.1~FR-9.3，仅 ADMIN。**无删除接口**（FR-9.2 离职置停用）。单测 `EmployeeServiceImplTest` 23 项，重点覆盖管理员保护（1011/1012）与服务端强制字段。契约见 `docs/api/03-员工管理-接口契约.md`。前端 `views/system/employee/` 列表页已落地（搜索区 + 工具栏 + 表格 + 分页 + 新增/编辑/调岗/重置密码弹窗），路由已从占位组件切换为真实页面。
- ✅ 前端工程骨架：`car-sales-web`（Vue 3.5 + Element Plus 2.14 + Vite 7 + Pinia 3 + vue-router 4 + Axios + ECharts 6 + decimal.js），`npm run lint` 0 error / 0 warning、`npm run build` 通过。已落地：登录页、主布局（侧边菜单按角色过滤 + 面包屑 + 消息铃铛 + 用户下拉）、路由与权限守卫、Axios 拦截器（2.7 错误处理约定 + token 滑动续签单飞）、字典/消息/用户 Pinia store、WebSocket 客户端（心跳 + 指数退避重连 + 去重 + 401 关闭）、`useDict`/`usePagination`/`useLogout` 组合式函数、校验规则与金额工具、员工管理页。
- ✅ 一期品牌车型管理：`BrandController` + `VehicleModelController` + Service（品牌/车型分页、选项、详情、新增、编辑、启停用），落地 FR-9.4~FR-9.7；品牌下有车型禁删、车型被车辆引用时锁品牌、金额区间与预警阈值倒挂拦截。单测 `BrandModelServiceImplTest` 覆盖。契约见 `docs/api/04-品牌车型分类-接口契约.md`。前端 `views/system/basic/`（品牌/车型双 Tab）+ `api/brandModel.js`，路由已切真实页面。
- ✅ 一期车辆档案与库存：`VehicleController` + `StockAlertController` + Service（车辆分页/详情/新增入库/编辑/删除/库存汇总 + 预警分页/标记处理），落地 FR-4.1~FR-4.5、FR-5.9；录入即入库（状态固定「在库」）、VIN 大写归一查重（3004）、VIN 不可改（3011）、已售不可删（4012）、入库写库存日志、按车型阈值 upsert 预警（默认 2/20 兜底）、预警防重复处理（4016）。契约见 `docs/api/05-车辆档案与库存-接口契约.md`。前端 `views/vehicle/`（车辆列表 + 库存汇总 + 入库/编辑/删除/详情 + 库存预警页）+ `api/vehicle.js`，4 个路由已切真实页面。
- ✅ 前端首页与个人中心：`views/dashboard/index.vue`（欢迎语 + 角色/账号 + 快捷入口）、`views/profile/index.vue`（修改密码表单，≥8 位、两次一致，成功后清登录态跳登录页，支持 `forcePwd=1`），`/dashboard`、`/profile` 已切真实页面。
- ✅ 二期客户管理 + 跟进记录：`CustomerController` + `CustomerServiceImpl`（客户分页/详情/新增/编辑/删除/转移归属 + 跟进记录查询/新增），落地 FR-3.1~FR-3.8；SALES 数据归属强制本人、同销售名下手机号唯一（3006）、已关联订单禁删（4013）、新增跟进回写客户 `next_follow_time`。契约见 `docs/api/06-客户管理-接口契约.md`。前端 `views/customer/index.vue`（列表 + 新增/编辑 + 详情抽屉含跟进时间线 + 转移归属）+ `api/customer.js`，`/customer/list` 已切真实页面。
- ✅ 二期销售订单 + 合同：`SalesOrderController` + `ContractController` + Service（订单 CRUD + 6 个状态命令 + 合同 CRUD），落地 FR-5.1~FR-5.9、FR-6.1~FR-6.5；订单状态机（CLAUDE.md 3.1）、防一车多卖原子占车（3.2）、收款确认原子联动（车辆已售 + 客户已成交，3.3）、订单号 `DD+日期+流水` / 合同号生成、流转日志、已登记合同禁取消（4008）。契约见 `docs/api/07-销售订单-接口契约.md`、`docs/api/08-合同管理-接口契约.md`。前端 `views/order/index.vue`（列表 + 详情抽屉含流转日志时间线 + 状态命令按钮）+ `views/contract/index.vue` + `api/order.js`/`api/contract.js`，5 个路由已切真实页面。
- ✅ 三期售后回访：`RevisitController` + `RevisitService`（回访任务分页/详情/登记回访/关闭任务 + 回访记录分页/按任务查询），落地 FR-8.1~FR-8.5；交车登记同事务幂等生成回访任务（计划回访日期 = 交车日 + 7 天，`uk_revisit_order` 唯一约束防重）；乐观锁 `@Version` 防并发关闭；`VisitTaskStatus`（待回访1→已回访待关闭2→已关闭3）状态机。契约见 `docs/api/09-售后回访-接口契约.md`。前端 `views/revisit/task.vue`（任务列表 + 详情抽屉登记回访/关闭）+ `views/revisit/record.vue`（记录列表）+ `api/revisit.js`。
- ✅ 三期数据统计：`StatisticsController` + `StatisticsService`（销售/库存/客户三维统计，11 个聚合 SQL 直接基于业务表实时聚合，不建冗余统计表），落地 FR-10.1~FR-10.8；销售月度趋势/品牌/车型/销售顾问维度 + 库存卡片明细 + 客户意向/来源/满意度分布。契约见 `docs/api/10-数据统计-接口契约.md`。前端 `views/statistics/`（sales/stock/customer 三页 ECharts 折线/柱状/饼图 + 卡片）+ `api/statistics.js`。
- ✅ 三期站内消息 + WebSocket 实时推送：`MessageController` + `MessageService`（分页/未读数/单条已读/全部已读）+ 原生 WebSocket（`/ws/messages`，JWT 握手鉴权 + 按员工ID分组会话 + 心跳 ping/pong + 消息先落库后推送 + 事务提交后触发 + 推送失败隔离），落地 FR-11.1~FR-11.7；埋点覆盖订单提交/审核/收款/取消/交车、回访任务生成、库存预警。契约见 `docs/api/11-站内消息-接口契约.md`。前端 `views/messages/index.vue`（消息中心）+ `websocket/` 客户端封装。
- ✅ 三期异步导出：`ExportTaskController` + `ExportTaskService` + `ExportExecutor`（`@Async("exportTaskExecutor")` + FastExcel 写 xlsx，任务状态机 处理中1→成功2/失败3，并发上限 3，报表级权限校验），落地 FR-10.9~FR-10.10；导出内容复用统计聚合保证「导出内容与筛选一致」。契约见 `docs/api/12-异步导出-接口契约.md`。前端 `views/export/tasks.vue`（记录列表 + 新建导出弹窗 + 下载）+ `api/exportTask.js`。
- ✅ 订单状态机 / 金额 / 数据归属权限单测：`SalesOrderServiceImplTest` 36 项（2026-12-01），覆盖状态机全部合法流转与非法跳级拦截（提交/审核通过/驳回/撤回/收款确认/取消/交车/编辑/删除）、防一车多卖（占车失败整单失败且状态不变）、收款确认数据联动（车辆已售 + 客户已成交）、交车生成回访任务、金额缺省补 0 与成交价不被篡改、订单号流水递增、SALES 本人/FINANCE 只读/越权 2002 等数据归属规则。全量 `mvn test` 101 项全绿（认证 16 + 品牌车型 24 + 员工 23 + 订单 36 + 骨架 2）。

**遗留待修 / 待确认**

- ✅ 依赖已联网补齐（2026-12-01）：`spring-boot-starter-websocket 2.7.18`（parent 管理，与 Boot 2.7.18 匹配）+ `cn.idev.excel:fastexcel 1.3.0`（EasyExcel 官方继任，因 `com.alibaba:easyexcel` 全版本在阿里云/中央仓库均 404 无法下载）。`mvn compile` 全量源文件 BUILD SUCCESS（三期新增回访/统计/消息/导出模块后共 197 个 Java 源文件）；
- ⚠️ 枚举实现为自定义 `IntegerCodeEnum`，与 6.4.1 规定的 `IEnum<Integer>` 口径不一致（`IntegerCodeEnum` 的 Javadoc 已记录原因：MP 的 IEnum 配合带方法体的枚举常量会编译失败），需确认是否接受该偏离；
- ✅ 基础安全响应头已补（`SecurityHeadersFilter`：`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy: strict-origin-when-cross-origin`）；⚠️ 限流尚未实现（FR 未要求，属可选加固项，引入需说明方案）；✅ `/health`、`/ready` 标准端点与优雅停机（`server.shutdown=graceful`，等待上限 30s）已落地；
- ✅ `HealthController` 联调自检接口（`/api/system/admin-check`、`/api/system/param-check`、旧 `/api/system/health`）已删除；现为根路径 `/health`、`/ready` 探针（无 `/api` 前缀、无需登录，`/ready` 校验数据库连接，异常返回 503）；
- ✅ **端口已统一**：`application-dev.yml` 固定开发端口 `18080`（与前端 `.env.development` 的 `VITE_PROXY_TARGET` 一致，可用 `APP_SERVER_PORT` 覆盖）；`application.yml` 保留 `8080` 作为非 dev 默认端口；
- ⚠️ **审计字段类型不一致**：全库 18 张表的 `create_by`/`update_by` 为 `VARCHAR(64)`（`init.sql` 写入 `'system'`），而 `BaseEntity` 原声明为 `Long`——读取 admin 等行时会反序列化失败（登录链路硬阻塞）。本轮已将 `BaseEntity` 与 `MetaObjectHandler` 统一为 `String`，但 `sql/schema.sql` 与实体口径需再复核一次；
- ⚠️ 密码复杂度规则需求文档未定义，前端 `utils/validate.js` 与后端 `ChangePasswordForm` 均只做长度兜底（≥8 位），后端明确后需同步收紧；
- ⚠️ `POST /api/employees/{id}/reset-password` 不是显式 FR（依据 `AppProperties` 既有注释「重置密码时使用」推导），已纳入并在契约 §五 标注为待确认，如超出一期范围可直接删除；
- ✅ 三期端到端联调已在本机真实 MySQL 上冒烟跑通（回访任务/记录、销售/库存/客户统计、消息未读数、导出任务分页均返回 code 0 结构正确）；异步导出端到端跑通（提交 → 异步生成 xlsx → 状态转「成功」→ 下载，返回合法 xlsx）；WebSocket 握手 101 成功（JWT 握手鉴权通过）。前端占位组件已全部切换为真实页面。
- ✅ FOLLOW_UP_DUE「跟进到期提醒」已实现：`FollowUpReminderServiceImpl` 按 `app.follow-up.remind-cron`（默认每 10 分钟）扫描「跟进中且 `next_follow_time <= 当前时间`」的客户，向所属销售顾问推送 `FOLLOW_UP_DUE`（`CUSTOMER`/客户ID）；同一到期时间按消息表去重（`MessageMapper.countFollowUpDue`），单条异常隔离。单测 `FollowUpReminderServiceImplTest` 5 项；
- ✅ 导出文件到期自动清理已实现：`ExportFileCleanupServiceImpl` 按 `app.export.retention-days`（默认 7 天）与 `app.export.cleanup-cron`（默认每天 03:30）删除 `upload/export/` 下超期文件，仅删磁盘文件、保留任务记录（下载返回 5004），并校验路径必须在导出目录内。单测 `ExportFileCleanupServiceImplTest` 3 项。

**已修复（本轮）**

- ✅ JWT 有效期由 `28800`（8 小时）改为 `1800`（30 分钟），并新增 `POST /api/auth/refresh` + 前端拦截器「剩余不足一半时单飞续签」，落地 FR-1.4「无操作超时」语义；
- ✅ 删除 `Employee` 实体的 `gender` 字段（需求 FR-9.1 员工无性别，`Gender` 字典仅属 `t_customer.gender`），该字段会让 MP 生成引用不存在列的 SQL；同时补回实体缺失的 `remark` 字段（表中有该列且 `init.sql` 在用）；
- ✅ `sql/dict.sql` 补登 `Gender` 字典头（原 24 个头 / 25 个字典项，与需求 6.4.1 表格 25 行不符），同步修正 CLAUDE.md 与验收标准中的「24 个字典」为 25；
- ✅ `WebConfigurer` 白名单由整段 `/api/auth/**` + `/api/dicts/**` 收窄为仅 `/api/auth/login`：改密/当前用户/续签/退出都需要登录态，字典按需求 3.3 须校验登录（登录页不需要任何下拉字典）；
- ✅ `AppProperties` 补 `@PostConstruct` 启动期集中校验（JWT 密钥长度、有效期、登录安全参数、库存阈值不倒挂、CORS 来源非空），并补 `app.stock.default-alert-min/max` 配置项（FR-4.3 / FR-9.7 的「车型未配置阈值时兜底」此前无配置可读）；
- ✅ 新增 `PageQuery` 分页入参基类（`pageSize` 上限 200 与 `MybatisPlusConfig` 的 `MAX_PAGE_SIZE` 对齐）；新增 `EmployeeConverter` 统一 Entity→VO 转换，避免认证与员工管理两处转换逻辑漂移；
- ✅ 清理前端路由 22 处无人消费的 `external: true` 标记（与 `component: NotImplemented` 语义重复，两处需手工同步易失真），「是否已开发」改以 component 指向为唯一事实源。
- ✅ 补登 `VehicleStatus` 车辆库存状态字典头 + 4 条字典项（`sql/dict.sql`），并同步数据库（录入/编辑后按车型阈值触发预警依赖该字典）；
- ✅ 修复 `BrandModelServiceImplTest` 一处编译错误（`VehicleModelQuery` 未导入，改全限定名）；
- ✅ 前端补 `formatDate` 工具（兼容后端日期以数组序列化的既有现象），车辆/预警页日期正常展示；
- ✅ `VIN_DUPLICATED` 错误信息修复（`BizException` 传 `ResultCode` + msg 覆盖了默认前缀，改显式拼装完整提示）。
- ✅ 修复异步导出 `@Async` + 事务竞态（任务永远停在「处理中」）：`ExportTaskServiceImpl.submit` 原在事务内直接调 `@Async` 方法，异步线程于事务提交前 `selectById` 查不到刚插入的任务即 `return`，导致任务卡死；改为 `TransactionSynchronization.afterCommit` 回调在事务提交后再触发异步执行，端到端验证任务正常转「成功」并产出 xlsx。
- ✅ 修复 `BrandModelServiceImplTest` 3 项历史失败（2026-12-01）：2 处 `verify(deleteById(id))` 与 MyBatis-Plus `removeById` 实际走 `deleteById(entity)` 重载不符（改按实体匹配）；1 处 `never().countByModelId` 断言与实现不符（`updateProfile` 末尾 `getDetail` 会查引用数，改为 stub 被引用场景验证「brandId 未变静默通过」的真实语义）。
- ✅ 全站筛选「变更即查询」（2026-12-01）：15 个带查询区的页面/面板（车辆、库存预警、订单、合同、客户、跟进记录、回访任务/记录、消息、导出、客户统计、首页销售面板、员工、品牌/车型）共 44 处筛选控件统一 `@change` 自动触发查询，文本框回车/失焦/清空即查，查询按钮保留作手动兜底。

**未开始**

- ✅ ~~一期~~：**一期已全部完成**（认证登录、字典、员工管理、品牌车型、车辆档案、库存预警）
- ✅ ~~二期~~：**二期已全部完成**（客户/跟进 + 销售订单/合同核心链路）
- ✅ ~~三期~~：**三期已全部完成**（售后回访 + 统计面板 + 导出 + WebSocket 实时消息）
- ✅ 前端业务页面：回访/统计/消息中心/导出记录已全部切换为真实页面（一~三期全部页面落地）
- ✅ ~~单测~~：**订单状态机 / 金额 / 数据归属权限单测已补齐**（`SalesOrderServiceImplTest` 36 项 + 既有 65 项，全量 101 项全绿）
- ✅ 验收走查留痕：`docs/验收走查-第9章.md` 已按需求第 9 章 12 条逐条记录代码/单测证据与待运行态复核项
- ⬜ 遗留收尾：密码复杂度规则待需求明确（前后端目前仅 ≥8 位兜底）；限流属可选加固项待确认；运行态端到端走查需本机联调环境

**下一步顺序**：一~三期开发与核心单测均已完成，后续收尾（探针、端口统一、FOLLOW_UP_DUE 定时任务、导出文件到期清理）已落地。剩余：① 需求明确后收紧密码复杂度；② 有联调环境时按 `docs/验收走查-第9章.md` 的待复核项做一轮真实浏览器走查并补记录。

---

## 二、编码规范

### 2.1 分层职责（严格遵守）

| 层 | 职责 | 禁止 |
| --- | --- | --- |
| Controller | 接收参数、调用 Service、返回 `Result<T>` | 禁止写业务逻辑、禁止直接调 Mapper、禁止 try-catch 吞异常 |
| Service | 业务逻辑、事务控制、权限/状态校验、Entity → VO 转换 | 禁止把 Entity 暴露给 Controller；禁止在 Controller 拼装 VO |
| Mapper | 数据访问 | 禁止写业务判断 |

- Service 对外只返回 VO/DTO，Entity 不出 Service；VO 转换在 Service 完成；
- 事务注解 `@Transactional(rollbackFor = Exception.class)` 只加在 Service 实现类的写操作方法上；
- 跨模块调用走 Service，不允许 A 模块的 Service 直接注入 B 模块的 Mapper。

### 2.2 命名规范

| 对象 | 规则 | 示例 |
| --- | --- | --- |
| 包名 | 全小写 | `com.carsales.service.impl` |
| 类名 | 大驼峰 | `SalesOrderServiceImpl` |
| 方法/变量 | 小驼峰，动词开头 | `createOrder`、`pageQueryCustomer` |
| 常量/枚举值 | 全大写下划线 | `ORDER_STATUS_PENDING_AUDIT` |
| 数据库表 | 小写下划线，业务前缀 | `t_vehicle`、`t_customer`、`t_sales_order` |
| 数据库字段 | 小写下划线 | `vin_code`、`intent_level` |
| REST 路径 | 全小写中划线；CRUD 资源名用**复数名词**，状态命令例外（见 2.3） | `/api/sales-orders`、`/api/brands/{id}/models` |
| 入参对象 | `XxxQuery`（查询）/ `XxxForm`（新增修改） | `VehicleQuery`、`OrderCreateForm` |
| 出参对象 | `XxxVO` | `OrderDetailVO` |

### 2.3 RESTful 接口规范

**URL 与 HTTP 方法约定**：CRUD 接口遵循 REST：URL 只描述资源（复数名词），动作由 HTTP 方法表达，CRUD 路径中禁止出现动词。

| 操作 | 方法 + 路径 | 示例 |
| --- | --- | --- |
| 分页/列表查询 | `GET /api/{资源}`（条件走 Query 参数） | `GET /api/vehicles?brandId=1&status=1&pageNum=1&pageSize=10` |
| 查询详情 | `GET /api/{资源}/{id}` | `GET /api/customers/5` |
| 新增 | `POST /api/{资源}` | `POST /api/vehicles` |
| 全量修改 | `PUT /api/{资源}/{id}` | `PUT /api/brands/2` |
| 部分修改 | `PATCH /api/{资源}/{id}` | `PATCH /api/employees/3`（仅改状态字段） |
| 删除（逻辑删除） | `DELETE /api/{资源}/{id}` | `DELETE /api/customers/5` |
| 子资源 | `GET /api/{资源}/{id}/{子资源}` | `GET /api/sales-orders/5/logs`（订单流转日志）、`GET /api/customers/5/follow-ups`（某客户的跟进记录） |

**状态流转命令（REST 的受控例外）**：订单的提交、审核、驳回、撤回、收款确认、取消、交车登记不是 CRUD，采用「资源 ID + 命令」的 `POST` 形式（参考 Stripe 等支付/订单 API 的 `/confirm`、`/cancel` 命令风格），命令名用小写中划线。**禁止前端直接 `PATCH` 订单 `status` 字段**；状态机、权限、数据归属必须由 Service 校验：

- `POST /api/sales-orders/{id}/submit` 提交审核（销售顾问本人；草稿/已驳回 → 待审核，同一事务内原子占用车辆）
- `POST /api/sales-orders/{id}/audit` 审核（管理员；body: `{pass: true/false, reason: "..."}`，驳回时 reason 必填；驳回后释放车辆）
- `POST /api/sales-orders/{id}/withdraw` 撤回（销售顾问本人；待审核 → 草稿，释放车辆）
- `POST /api/sales-orders/{id}/payment-confirm` 收款确认（财务；已审核 → 已完成）
- `POST /api/sales-orders/{id}/cancel` 取消（草稿/待审核/已驳回本人或管理员；已审核仅 ADMIN；释放车辆）
- `POST /api/sales-orders/{id}/delivery` 交车登记（已完成且未交车；销售顾问本人或管理员；body 可传 `deliveryDate`）

> 命令接口必须校验当前状态；重复调用（重复提交、重复审核、重复收款、重复交车）返回业务错误，禁止重复写日志、重复占车或重复交车。

**HTTP 状态码约定**：`200` 成功；`201` 仅用于 `POST` 新增资源（响应体仍为 `Result<T>`，`Location` 头可选）；`400` 参数校验失败；`401` 未登录/token 失效；`403` 无权限（角色或数据归属不符）；`404` 资源不存在；`500` 系统异常。业务级失败（如「VIN 已存在」「订单状态不允许该操作」）返回 `200` + 响应体业务错误码，便于前端统一提示；HTTP 4xx 只表示协议/认证/权限/资源不存在，不承载业务码。

**统一响应体** `Result<T>`：`{ code, msg, data }`；`code=0` 成功，非 0 为业务错误码，在 `common/ResultCode` 枚举中集中定义（如 `1001` VIN 重复、`2001` 订单状态不允许操作）。分页统一返回 `PageResult<T>`：`{ total, records, pageNum, pageSize }`，`records` 为空时返回空数组，禁止返回 `null`。

**其他约定**：

- Controller 统一 `@RestController` + `@RequestMapping("/api/{资源}")`，方法按语义使用 `@GetMapping` / `@PostMapping` / `@PutMapping` / `@PatchMapping` / `@DeleteMapping`；
- 路径变量用 `@PathVariable`，查询条件用 `@RequestParam` 或 Query DTO，请求体用 `@RequestBody`；
- 请求与响应统一 `Content-Type: application/json; charset=UTF-8`；
- 全局异常处理器 `@RestControllerAdvice` 统一捕获：`BizException` → `200` + 对应业务错误码与 msg；`AuthException` → `401`；`ForbiddenException` → `403`；校验异常 → `400` + 第一条校验错误；其他异常 → `500` +「系统繁忙」并记录 error 日志，**禁止把堆栈信息返回给前端**；
- 业务失败一律 `throw new BizException(ResultCode.XXX)`；权限失败 `throw new ForbiddenException(...)`，未登录 `throw new AuthException(...)`，禁止用 `BizException` 表达 401/403，否则会被全局处理器包装成 200；
- 时间统一格式 `yyyy-MM-dd HH:mm:ss`（Jackson 全局配置）；金额统一用字符串返回（`BigDecimal.toPlainString()`），避免 JS 精度问题，前后端按字符串处理；
- 前端 `src/api/` 中的接口封装必须与本节 URL 规范一一对应。

**站内消息接口（WebSocket 之外的查询通道）**：消息中心数据走 REST，不通过 WebSocket 拉取历史；

- `GET /api/messages`（条件：`eventType`、`isRead`，分页）分页查询本人消息，按推送时间倒序；
- `GET /api/messages/unread-count` 查询本人未读数（供顶部角标）；
- `PATCH /api/messages/{id}/read` 标记单条已读；`PATCH /api/messages/read-all` 全部标为已读；
- 仅可操作 `receiver_id` 为当前登录人的消息，越权访问他人消息按 403 处理；WebSocket 只负责实时推送新消息，历史消息一律走上述接口。

**异步导出接口**：导出报表不是 CRUD，按「任务资源」建模，提交与查询分离；

- `POST /api/export-tasks` 提交导出任务（body: `reportType` + 查询条件），立即返回 `201` + 任务对象（`id`、`status=1`）；任务在请求返回后异步执行；
- `GET /api/export-tasks` 分页查询本人导出记录（`ADMIN` 可查全部），按创建时间倒序；
- `GET /api/export-tasks/{id}` 查询单任务状态；`status=2` 时返回下载地址；
- `GET /api/export-tasks/{id}/file` 下载文件（`Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`）；仅任务发起人或 `ADMIN` 可下载，他人任务返回 403；文件不存在/已过期返回业务错误码；
- 提交时校验导出权限（按需求 FR-10.10）与并发上限（同一员工处理中任务 ≤3），超限返回业务错误码，不抛 HTTP 4xx；

### 2.4 参数校验规范

- 所有 Form/Query 入参用 JSR-303 注解校验（`@NotBlank`、`@NotNull`、`@Pattern`、`@DecimalMin` 等），Controller 用 `@Validated`，请求体加 `@Valid`；
- 手机号：`^1[3-9]\d{9}$`；VIN：`^[A-HJ-NPR-Z0-9]{17}$`（标准 VIN 不含 I/O/Q）；
- 金额：`BigDecimal`，`decimal(12,2)`，加 `@DecimalMin("0.00")`、`@Digits(integer = 10, fraction = 2)`，禁止负数、禁止用 `double/float` 参与金额计算；
- 业务级校验（唯一性、状态前置条件、数据归属）在 Service 层做。

### 2.5 数据库规范

- 每张业务表必备审计字段：`create_by`、`create_time`、`update_by`、`update_time`、`deleted`（逻辑删除标记，0/1）；需要并发控制的表加 `version INT NOT NULL DEFAULT 0`；
- 站内消息表 `t_message`：`event_type` 用字符串编码（见需求 6.5），`biz_type` 取字符串编码（`BizType`：`SALES_ORDER` 销售订单、`CUSTOMER` 客户、`VEHICLE_MODEL` 车型、`CONTRACT` 合同、`REVISIT_TASK` 回访任务），`biz_type`/`biz_id` 弱关联业务对象不建物理外键，`receiver_id` 建普通索引，按接收人 + 是否已读查询；消息只增改（读状态），不做物理删除；
- 主键统一 `id BIGINT AUTO_INCREMENT`；
- 删除一律**逻辑删除**（`deleted=1`），禁止物理删除业务数据；字典/分类数据被引用后只能停用不能删；
- 唯一约束：`vin_code`、员工 `account`、合同 `contract_no`、客户 `(sales_id, phone)`、车型 `(brand_id, model_name)`、合同/回访任务 `order_id` 建**「业务键 + `deleted`」复合唯一索引**（`UNIQUE KEY uk_vehicle_vin (vin_code, deleted)`）；这是 MyBatis-Plus 逻辑删除的标准写法——未删除行 `deleted=0` 参与唯一性判定，已删除行 `deleted=1`；**注意同一业务键只能被软删除一次**（第二次删除会与既有 `(业务键,1)` 冲突），已删除记录如需恢复由 ADMIN 走「恢复」而非再次删除；**禁止用生成列引用 `id` 构造 `alive` 列**（MySQL 8.0 报 `ERROR 3109: Generated column cannot refer to auto-increment column`）；`order_no`、`contract_no` 生成后永不复用，`uk_order_no (order_no)` 不带 `deleted`；
- 库存预警表 `t_stock_alert` 按「车型 + 预警类型」唯一（`UNIQUE KEY uk_model_type (model_id, alert_type)`），一个车型同一类型只保留一条当前预警记录；触发用 `INSERT ... ON DUPLICATE KEY UPDATE`（upsert）更新当前在库数、阈值、`alert_time`，**禁止每次触发新增一行**，否则预警列表会重复堆积；处理时更新 `handle_status`/`handled_by`/`handled_time`，再次触发时重置为未处理；
- 员工表只存 `role`（ADMIN/SALES/STOCK/FINANCE），**不设岗位字段**；权限一律按角色判定，避免角色 × 岗位双重维度；
- 状态、类型字段用 `TINYINT` 存编码；**意向等级按需求 6.3 用 `CHAR(1)` H/A/B/C**，客户来源、跟进方式、满意度用统一枚举编码；禁止在代码里散落魔法数字；**站内消息 `event_type` 例外，按需求 6.5 用字符串编码**；
- 枚举统一放在 `common/enums`，实现 MyBatis-Plus 的 `IEnum<Integer>`（TINYINT 类）或 `@EnumValue`（字符串类，如 `EventType`、`BizType`、`IntentLevel`），由 MP 自动映射，禁止手写 switch 转码；
- **0 值语义统一**（所有带「0」的枚举必须归入下列两类之一，禁止混用）：
  - 「进行中」类（预警处理、回访任务、导出任务）：**从 1 开始**，`1` 待处理 → `2` 已处理/已关闭；`0` 不允许出现；
  - 「有效/失效」类（员工状态、启用状态、是否已读）：`1` 有效/已读、`0` 无效/未读；
  - 不在 SQL 中靠 `=0` / `<>0` 推断业务含义，一律用命名常量；
- 异步导出表 `t_export_task`：`status`（`ExportStatus`：1 处理中 / 2 成功 / 3 失败）、`report_type`、`query_params`（JSON 字符，保存导出时的筛选条件，对应 Q9「导出内容与筛选一致」）、`file_path`、`file_size`、`fail_reason`、`create_by`、`finish_time`；文件存本地磁盘（与图片同一存储根目录下的 `export/`），定时清理过期文件；同一员工允许并发导出数需限制（如 3 个），超限返回业务错误；导出任务在**业务事务提交后**异步执行（`@Async` 或应用内事件，不允许在请求线程里同步生成大文件），完成后走 3.7 站内消息通知发起人；
- 外键关系只在代码层维护（不建物理外键），关联字段建普通索引（如 `t_sales_order.customer_id`、`vehicle_id`、`sales_id`）；
- 复杂查询（多表关联统计）写 Mapper XML，禁止用字符串拼接 SQL（防注入）；
- Mapper XML 禁止 `SELECT *`，列名显式并用 `resultMap` 映射；参数一律 `#{}`，禁止 `${}`（排序字段用白名单）；分页用 MyBatis-Plus 分页插件；
- 建表与初始化脚本统一放 `sql/` 目录，改表必须同步更新脚本；编码字典初始化脚本为 `sql/dict.sql`（建 `t_dict` / `t_dict_item`，`dict_code` 与 `common/enums` 中的枚举类名一一对应），新增或调整枚举时必须同时改 `sql/dict.sql` 与需求文档 6.4.1/6.5；下拉选项统一由 `GET /api/dicts/{dictCode}` 读取字典表，EasyExcel 导出按字典译码为中文名称。

### 2.6 权限与安全规范

- 登录态：登录成功签发 JWT，前端存 localStorage，Axios 请求头带 `Authorization`；后端拦截器解析后把 `LoginUser`（id、name、role）放入 `ThreadLocal`（`UserContext`），请求结束必须清理；JWT 有效期 30 分钟，如需“无操作超时”，前端在活动时续签或服务端记录 `last_active`；每次请求校验员工状态/角色（或 tokenVersion），停用/调岗立即生效；
- 登录安全：连续 5 次失败锁定账号 10 分钟；首次登录强制修改初始密码；修改密码必须验证原密码；员工表需有 `login_fail_count`、`lock_until`、`must_change_pwd`、`token_version` 字段；
- 接口权限用 `@RequireRole({Role.ADMIN})` 注解 + 拦截器统一校验；
- **数据级权限必须在 Service 层显式校验**，按模块判断：
  - `SALES`：客户/跟进/订单/合同/回访仅本人；
  - `FINANCE`：订单/合同/客户/跟进/回访只读，订单收款确认仅限「已审核」；
  - `STOCK`：车辆/库存增改查、库存预警处理，客户只读；
  - `ADMIN`：全部。
  不满足抛 `ForbiddenException`（HTTP 403）；拦截器只管角色，管不了数据归属；
- 密码 BCrypt：使用 `spring-security-crypto` 的 `BCryptPasswordEncoder`（只引该模块，不引 Security starter），禁止明文/MD5；
- 上传文件按场景白名单：车辆图片/品牌 Logo 为 jpg/png；合同附件为 pdf/jpg/png；单文件大小分别配置（默认车辆图 ≤2MB、合同附件 ≤10MB）；文件名用 UUID 重命名，禁止直接使用客户端文件名（防路径穿越）；
- 敏感操作（审核、驳回、收款确认、取消订单、交车登记、删除）必须记录操作人与时间。

### 2.7 前端规范

- 组件 `<script setup>` 组合式 API；页面放 `views/模块名/`，一个页面一个目录；组件文件名用 PascalCase；
- 前端统一 ESLint + Prettier：2 空格缩进、单引号、无分号；
- API 统一在 `src/api/` 按模块封装，页面内禁止直接写 axios 调用；
- Axios 拦截器统一处理：HTTP 401 → 清除登录态跳登录页；HTTP 403 → 提示无权限；HTTP 400 → 优先显示响应体 `msg`（校验错误），否则提示「参数错误」；HTTP 404 → 提示「资源不存在」；HTTP 2xx 但 `code != 0` → 弹 `ElMessage.error(msg)`；其余 HTTP 错误 → 提示「系统繁忙」；
- 路由守卫按角色过滤菜单与页面访问权限（与后端权限矩阵一致，前端隐藏 + 后端拦截双重保障）;
- 金额字段按字符串接收/展示；必须计算时用 `decimal.js` 等十进制库，禁止 `parseFloat` 后直接累加；
- 列表页统一结构：搜索表单区 + 操作按钮区 + 表格 + 分页；表单必填项加校验规则；
- 危险操作（删除、驳回）必须 `ElMessageBox.confirm` 二次确认。

### 2.7.1 WebSocket 实时消息规范

**连接与鉴权**

- 端点固定为 `/ws/messages`；使用原生 `WebSocketHandler` + `HandshakeInterceptor`，不引入 STOMP/SockJS；
- 握手阶段校验 JWT（从请求参数或子协议取 token，与 HTTP 拦截器同一套校验逻辑），未登录/令牌失效拒绝建立连接；`LoginUser` 存入 WebSocketSession 属性；
- 会话按「接收人员工ID」分组管理（`Map<Long, Set<WebSocketSession>>`），连接建立时加入、关闭/异常时移除，同一员工多连接均推送；
- 心跳：服务端与客户端定期互发心跳帧，超时未响应的连接由服务端清理；客户端检测断线后按退避策略自动重连（如 1s/2s/4s…上限 30s）。

**消息结构（统一 JSON）**

| 字段 | 说明 |
| --- | --- |
| `messageId` | 消息唯一ID（BIGINT 转字符串），前端据此去重 |
| `eventType` | 事件编码，取 6.5 字典常量（如 `ORDER_PENDING_AUDIT`），禁止散落字符串字面量 |
| `title` / `content` | 标题与内容摘要 |
| `bizType` / `bizId` | 关联业务类型与业务ID，用于点击跳转；bizId 按字符串传输 |
| `isRead` | 是否已读 |
| `pushTime` | 推送时间，格式 `yyyy-MM-dd HH:mm:ss` |

**服务端推送红线**

- 消息先落库（`t_message`）再推送：推送是"通知"，落库才是"送达凭据"；离线用户靠查询消息表补偿，不依赖 WebSocket 重放；
- **推送失败必须隔离**：推送逻辑不得抛异常穿透到业务 Service，不得影响订单/审核/收款等主流程事务；用 `try-catch` + `warn` 日志记录失败，必要时可异步化（如应用内事件）；
- 事件发送方在业务事务**提交后**触发推送，避免业务回滚后发出"幽灵消息"；
- 消息跳转链接在前端按权限矩阵二次校验，越权按 403 处理；服务端只推给事件表规定的接收人，不做全站广播。

**前端规范**

- WebSocket 客户端统一封装在 `src/websocket/`，页面内禁止直接 `new WebSocket()`；断线重连、心跳、消息去重集中处理；
- 收到的消息更新 Pinia 未读计数与消息列表；HTTP 401 清除登录态时须同时关闭 WebSocket 连接；
- 点击消息跳转对应业务详情路由；无权限时提示「无权限」，不跳空白页。

### 2.8 注释与日志

- 类/公共方法写 Javadoc（说明用途、关键参数、业务规则）；复杂业务逻辑（状态流转、金额计算）写行内注释说明**为什么**；
- 日志用 Slf4j：关键业务节点（下单、审核、收款、状态变更）打 `info`；业务异常打 `warn`（带业务码/主键）；系统异常打 `error` 带堆栈；禁止 `System.out.println`；
- Git 提交信息格式：`类型: 描述`（`feat:` / `fix:` / `docs:` / `refactor:` / `chore:`），一次提交只做一件事。

### 2.9 Java / Spring 代码风格（通用约定）

- 使用构造器注入（手写构造器或 Lombok `@RequiredArgsConstructor`），禁止字段 `@Autowired`；
- 时间统一 `LocalDateTime` / `LocalDate`，禁止 `java.util.Date` / `Calendar`；Jackson 全局配置时间格式；
- 金额统一 `BigDecimal`，比较用 `compareTo`，除法指定 `RoundingMode` 与 scale；禁止 `double/float`；
- BIGINT 主键在 JSON 中建议统一序列化为字符串（Jackson `ToStringSerializer`），前端按字符串处理，避免 JS 精度丢失；
- 字符串判空用 `StringUtils.hasText`；Service 返回集合时返回空集合，不返回 `null`；
- JSON 序列化只用 Jackson，禁止 FastJSON；DTO/VO 不得直接用 Entity 代替；
- 日志用 `@Slf4j` + 占位符，禁止字符串拼接和 `System.out`；系统异常日志必须带堆栈，业务异常用 `warn` 记录业务码与关键参数；
- 统一异常：业务失败 `BizException`，权限失败 `ForbiddenException`，未登录 `AuthException`；禁止 `e.printStackTrace()`；
- 单元测试用 JUnit 5 + Mockito；状态机、金额计算、权限校验必须有测试；
- 代码格式：UTF-8、4 空格缩进、单行不超过 120 字符、禁止通配符 import。

### 2.10 接口契约先行（前后端协同红线）

前后端分离开发，**接口必须先留好再各自实现**，禁止一侧凭猜测写另一侧等着改。

**契约先行**：每个模块开工前，先在 `docs/api/{模块}-接口契约.md` 写清该模块全部接口，内容包含：

| 契约要素 | 说明 |
| --- | --- |
| 路径 + 方法 | 遵守 2.3 REST 规范（复数名词、状态命令例外） |
| 权限 | 允许角色（对应需求 3.2 矩阵）+ 数据范围（本人/全部/只读） |
| 入参 | 字段名、类型、是否必填、校验规则（与 2.4 一致）、所在 Query 或 Form |
| 出参 | VO 字段名与类型，分页接口标明 `PageResult<T>` 结构 |
| 业务错误码 | 该接口可能返回的 `ResultCode`，前端据此提示 |
| 状态 | `已实现` / `契约已定，待后端` / `契约已定，待前端` / `草案` |

**双侧预留**：契约定稿后，两侧各自把「壳」留出来，任一侧不阻塞另一侧：

- 后端：`Controller` 路径与 `Service` 接口方法签名先落地，实现可暂抛 `BizException(ResultCode.SYSTEM_ERROR)` 或标 `// TODO 一期实现`；**禁止留返回假数据的实现**，避免前端误判已通；
- 前端：`src/api/{模块}.js` 按契约封装完毕，页面可先对着封装开发；接口未实现时由 axios 拦截器统一提示，不在页面里 mock 数据冒充真实响应；
- 前端封装的路径**只能来自契约文档**，禁止在页面里现编 URL（CLAUDE.md 2.7：页面内禁止直接写 axios 调用）。

**单一事实源与变更流程**：

- 契约文档是接口的事实源；`src/api/*.js` 与 `Controller` 都是它的实现，三者不一致时**以契约为准**，发现实现与契约冲突先提出再改；
- 改路径、改字段名、改类型、加必填项，必须在**同一次提交**内同步：契约文档 + 后端（Controller/DTO/VO）+ 前端（api 封装/页面/类型），禁止只改一侧；
- 字段口径不在契约里重复约定，但必须遵守：金额字符串（2.3）、BIGINT 转字符串（2.9）、时间 `yyyy-MM-dd HH:mm:ss`（2.3）、分页 `PageResult`（2.3）、业务码走 HTTP 200（2.3）；
- 新增枚举/字典时，契约中引用 `DICT_CODE` 编码，同时改 `sql/dict.sql` 与需求 6.4.1/6.5（2.5）。

**完成模块时的自查**（配合第五节第 4 条）：契约文档状态列是否已全部标为 `已实现`；前端 `src/api/` 是否无遗留的待实现路径；后端是否有 Controller 声明了契约里没有的接口（多余接口要么补契约要么删）。


---

## 三、注意事项（业务红线）

以下规则来自需求文档已确认的业务决策，**任何实现不得违反**：

### 3.1 订单状态机（需求文档 4.2）

```
草稿 --提交--> 待审核 --审核通过--> 已审核 --收款确认--> 已完成
待审核 --驳回--> 已驳回 --修改后重新提交--> 待审核
待审核 --撤回--> 草稿
草稿/待审核/已驳回 --取消--> 已取消（终态）
已审核 --仅 ADMIN 取消--> 已取消（终态，释放车辆）
```

1. 状态只能按上图流转，禁止跳级（如草稿直接到已完成）；允许的逆向/终止流转仅限：驳回（待审核→已驳回）、撤回（待审核→草稿）、取消（→已取消）。每次流转前必须校验当前状态与操作人；
2. 状态流转逻辑集中在一个方法/状态机类中实现，禁止在各 Controller 里散写 `setStatus`；
3. 每次流转写 `t_order_log` 流转日志（操作人、原状态、新状态、时间、备注）；
4. 驳回必须填写原因；
5. 「已审核」后销售顾问不可修改订单，仅 ADMIN 可取消重建；ADMIN 取消已审核订单时，车辆由「已预定」回退「在库」并写日志；
6. 「待审核」订单只读，销售顾问不得直接编辑；如需修改，必须先「撤回」到草稿，再编辑、重新提交；
7. 「已完成」是终态，不允许取消；交车不是订单状态，通过订单的 `delivered` / `delivery_date` 字段单独登记（见 3.3）。

### 3.2 防一车多卖（P0 红线）

- **占用规则**：草稿、已驳回、已取消订单**不占用**车辆；只有「待审核」「已审核」订单占用车辆（「已完成」车辆已售，不能再售）。因此同一车辆可以存在多张草稿，但同一时刻只能有一张处于「待审核」「已审核」「已完成」状态；
- **创建草稿**：仅校验车辆当前状态为「在库」，不做占用更新；
- **提交/重新提交**（草稿/已驳回 → 待审核）：在同一事务内执行 `UPDATE t_vehicle SET status='已预定' WHERE id=? AND status='在库'`，影响行数为 0 则抛业务异常「车辆已被其他订单占用」，订单状态不得变更；
- **释放**：撤回（待审核→草稿）、驳回（待审核→已驳回）、取消（待审核/已审核→已取消）时，在同一事务内将车辆由「已预定」回退「在库」；释放前确认该车确由当前订单占用；
- **完成**：财务收款确认（已审核→已完成）时车辆置「已售」，不可再释放；
- **并发控制**：校验 + 更新必须在同一事务内，使用 `UPDATE ... WHERE status='在库'` 的影响行数或 `version` 乐观锁，禁止先查后改的两段式写法。

### 3.3 数据联动（同一事务）

- **收款确认**（订单「已审核」→「已完成」）必须原子完成：订单状态更新 + 车辆状态置「已售」+ 客户状态置「已成交」+ 写流转日志。任何一步失败全部回滚；
- **交车登记**（订单「已完成」且 `delivered=0`）：单独事务更新订单 `delivered=1`、`delivery_date`，写操作日志；不改变订单状态，也不改变车辆「已售」状态。交车后合同锁定（见 3.6），并以交车为触发点生成待回访任务；
- 交车日期不得早于订单完成日期（按日期比较）；已交车订单不可重复登记交车。

### 3.4 唯一性校验

- VIN 入库前查重，重复禁止保存（提示具体重复的 VIN）；
- 员工账号、订单号、合同编号全局唯一；订单号生成规则 `DD + yyyyMMdd + 4位流水`，生成需防并发重复；
- 同一销售顾问名下客户手机号唯一，跨顾问允许重复。

### 3.5 删除限制

- 已售车辆、已关联订单的客户、已登记合同的订单：**禁止删除**（合同订单取消前须先删合同，见 3.6）；
- 品牌/车型被车辆引用后只能停用；
- 员工离职置「停用」，禁止删除账号（历史数据关联）。

### 3.6 其他

- 合同仅允许关联「已审核」「已完成」状态的订单；订单 `delivered=0` 时合同可编辑，`delivered=1` 后仅 ADMIN 可修改并留痕；
- 已登记合同的订单取消前，必须先由 ADMIN 逻辑删除合同并留痕；存在有效合同时禁止取消订单；
- 库存预警上下限按车型配置，车型未配置时用系统默认值兜底；
- 成交价以订单为准，允许与车辆档案销售价不一致；
- 统计报表数据必须与明细一致——统计 SQL 直接基于业务表聚合，禁止另建冗余统计表手工维护（本期数据量小，实时聚合足够）；
- 统计口径：已交车数按订单 `delivered=1` 统计，交车日期取 `delivery_date`；
- 需求文档第 11 章的 9 项业务决策 + 4 项补充决策 + Q14（实时能力）是已确认基线，实现与文档冲突时**以文档为准**，发现文档问题先提出再改。

### 3.7 实时消息（Q14 / 需求 5.11）

- 采用 WebSocket 站内推送（心跳 + 断线重连 + 消息落库补偿），本期不实现短信/微信/邮件等外部通知；
- 推送事件范围严格按需求 5.11.1 事件表，接收人按表限定，禁止全站广播或推送他人业务消息；
- 消息落库先于推送，推送失败隔离处理，不得导致业务操作失败或回滚；推送在业务事务提交后触发；
- 事件类型编码取需求 6.5 字典常量，禁止散落魔法字符串；跳转链接前端按权限矩阵二次校验。

---

## 四、常用命令

```bash
# 后端（在 car-sales-server/ 目录）
mvn spring-boot:run                 # 启动后端（dev profile 默认 18080；非 dev 默认 8080）
mvn clean package -DskipTests       # 打包

# 前端（在 car-sales-web/ 目录）
npm install                         # 安装依赖（本机源 registry.npmmirror.com，可用）
npm run dev                         # 启动开发服务器（默认 5173，代理 /api、/ws、/files → 后端）
npm run build                       # 生产构建，输出 dist/
npm run lint                        # ESLint 检查并自动修复
npm run format                      # Prettier 格式化 src 下的 js/vue/scss/json

# 数据库
mysql -uroot -p car_sales -e "source sql/schema.sql"  # 1. 建表（16 张业务表 + 字典表 2 张，可重复执行）
mysql -uroot -p car_sales -e "source sql/dict.sql"    # 2. 编码字典（26 个字典 / 106 条字典项）
mysql -uroot -p car_sales -e "source sql/init.sql"    # 3. 基础数据（管理员 admin/Admin@123 + 演示品牌车型，幂等）
```

**前端本机构建注意（Windows）**

本机 esbuild 在系统临时目录（`%LOCALAPPDATA%\Temp`）删除中间文件时会报 `Access is denied`，构建在 `rendering chunks` 阶段失败（模块转换已全部成功，非代码问题）。规避方式是把临时目录指到工程内：

```bash
cd car-sales-web
mkdir -p .tmp
TMPDIR="$PWD/.tmp" TEMP="$(cygpath -w "$PWD/.tmp")" TMP="$(cygpath -w "$PWD/.tmp")" npx vite build
```

`.tmp` 已加入 `.gitignore`；`npm run dev` 不受影响（开发服务器常驻，不触发该清理路径）。

**前端代理与端口**

`vite.config.js` 代理 `/api`（REST）、`/ws`（WebSocket，已开 `ws: true`）、`/files`（上传图片静态资源）三条路径到 `VITE_PROXY_TARGET`，该变量在 `.env.development` 中配置，**当前为 `http://localhost:18080`**，与后端 dev profile 端口一致（`application-dev.yml` 的 `server.port: ${APP_SERVER_PORT:18080}`）。后端端口变更时同步改 `.env.development` 与 `application-dev.yml`，不要改 `vite.config.js`。

**探针端点**：`GET /health`（存活，`{"status":"UP"}`）、`GET /ready`（就绪，检查数据库连接；异常返回 503 `{"status":"DOWN","checks":{"db":"DOWN"}}`），均在根路径、无需登录（不走 `/api` 前缀与拦截器）。

**本机离线构建（Maven 仓库不联网，务必按此执行）**

本机 `E:\maven\repo` 中的构件全部标记为来自 `central`，而 `settings.xml` 把 central 镜像成了 `aliyun-public`，直接离线构建会报 `cached from a remote repository ID that is unavailable in current build context`。仓库根目录的 `.mvn/maven.config` 已固化参数 `-Daether.enhancedLocalRepository.trackingFilename=-` 绕过该检查，**不要删除该文件**。

离线模式下插件前缀解析不可用，必须写全坐标：

```bash
# 编译（等价于 mvn compile）
mvn -o -B org.apache.maven.plugins:maven-compiler-plugin:3.10.1:compile

# 跑单元测试（surefire 已在 pom 中锁 3.2.5）
mvn -o -B org.apache.maven.plugins:maven-compiler-plugin:3.10.1:testCompile org.apache.maven.plugins:maven-surefire-plugin:3.2.5:test
```

- 依赖 `spring-security-crypto` 使用 **6.1.5**（本机仓库无 5.7.11），只用于 `BCryptPasswordEncoder`；
- WebSocket 与 Excel 导出依赖已联网补齐（`spring-boot-starter-websocket 2.7.18` + `cn.idev.excel:fastexcel 1.3.0`），见「遗留待修」；
---

## 五、给 Claude 的工作约定

1. **动手前先读需求文档对应章节**，功能实现必须覆盖文档中该模块的全部 FR 编号需求，不擅自砍需求、不擅自加需求；
2. 涉及状态流转、金额、权限、实时消息推送的代码，写完后自查一遍第三节红线；
3. 修改数据库结构时同步更新 `sql/` 脚本与本文档 1.3 节（如目录变化）；
4. 每完成一个模块，主动说明：实现了哪些 FR、涉及哪些表、有哪些接口，便于对照验收；
5. 遇到需求文档未覆盖的场景，先提问确认，不要自行假设；
6. 回复与代码注释使用中文。
