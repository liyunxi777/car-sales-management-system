# 汽车销售管理系统

面向传统汽车 4S 店的 B/S 整车销售管理系统，替代手工 Excel 管理，覆盖「车辆档案 → 新车入库 → 客户跟进 → 销售开单 → 订单审核 → 收款确认 → 合同登记 → 售后回访 → 数据统计」的整车销售全流程。单店规模，支持约 50 人并发。

> 需求文档见 [`docs/汽车销售管理系统-需求文档.md`](docs/汽车销售管理系统-需求文档.md)，接口契约见 [`docs/api/`](docs/api/)。

## 功能特性

| 模块 | 说明 |
| --- | --- |
| 登录与权限控制 | JWT 认证、四种角色权限矩阵、连续失败锁定、首次登录强制改密、滑动续签 |
| 车辆信息档案 | 车辆档案维护、品牌/车型分类、VIN 唯一校验 |
| 客户信息管理 | 客户档案、跟进记录、意向等级、数据归属（销售顾问仅本人） |
| 车辆库存管理 | 新车入库、库存查询、库存预警（上下限阈值） |
| 销售订单管理 | 订单状态机（草稿→待审核→已审核→已完成）、防一车多卖、订单审核、收款确认、交车登记 |
| 购车合同 | 合同登记、核对、交付后锁定 |
| 售后回访 | 回访任务、回访记录、满意度 |
| 后台管理 | 员工管理、品牌车型分类、字典 |
| 数据统计 | 销售/财务统计、库存统计、客户统计、报表导出 |
| 站内实时消息 | WebSocket 实时推送 + 消息落库 + 离线补偿 |

## 用户角色

| 角色 | 编码 | 职责概述 |
| --- | --- | --- |
| 系统管理员 | `ADMIN` | 员工管理、品牌车型维护、订单审核、全部数据与统计 |
| 销售顾问 | `SALES` | 本人客户/跟进/订单/合同/回访 |
| 库存管理员 | `STOCK` | 车辆入库、车辆档案维护、库存查询与预警处理 |
| 财务人员 | `FINANCE` | 订单收款确认、合同核对、销售/财务数据查看 |

完整权限矩阵见需求文档 3.2 节。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端框架 | Spring Boot 2.7.18（JDK 17） |
| 持久层 | MyBatis-Plus + MySQL 8.0（库名 `car_sales`） |
| 认证鉴权 | JWT（jjwt 0.11.5）+ 自定义拦截器 + `@RequireRole`；BCrypt（`spring-security-crypto`） |
| 接口风格 | RESTful API，统一响应体 `Result<T>`，状态流转用命令式 `POST` |
| 前端 | Vue 3 + Element Plus + Vite + Pinia + vue-router + Axios + ECharts |
| 实时消息 | Spring WebSocket（计划，依赖待补齐） |
| 报表导出 | EasyExcel（计划，依赖待补齐） |

## 项目结构

```
end/
├── docs/                         # 需求文档 + 接口契约（docs/api/）
├── sql/                          # 数据库脚本（按序执行）
│   ├── schema.sql                # 1. 建表
│   ├── dict.sql                  # 2. 编码字典
│   └── init.sql                  # 3. 基础数据（管理员 + 演示品牌车型）
├── car-sales-server/             # 后端 Spring Boot 工程
│   └── src/main/java/com/carsales/
│       ├── common/               # 统一返回、异常、枚举、converter
│       ├── config/               # 拦截器、跨域、MyBatis 等配置
│       ├── annotation/           # @RequireRole 等自定义注解
│       ├── interceptor/          # 登录/权限拦截器
│       ├── entity/ dto/ vo/      # 实体 / 入参 / 出参
│       ├── mapper/ service/ controller/
│       └── src/main/resources/
│           ├── mapper/           # Mapper XML
│           ├── application.yml   # 主配置
│           └── application-dev.yml
└── car-sales-web/                # 前端 Vue 3 工程
    └── src/
        ├── api/                  # 接口封装（按模块）
        ├── composables/          # useDict / usePagination / useLogout
        ├── layout/               # 主布局（侧边菜单 + 顶栏 + 消息铃铛）
        ├── views/                # 页面（按模块）
        ├── router/ store/        # 路由与权限、Pinia store
        ├── websocket/            # WebSocket 客户端封装
        └── utils/                # axios 封装、校验、常量、工具
```

## 快速开始

### 环境要求

- JDK 17、Maven 3.8+
- Node.js 18+、npm
- MySQL 8.0

### 1. 初始化数据库

```bash
mysql -uroot -p car_sales < sql/schema.sql   # 建表
mysql -uroot -p car_sales < sql/dict.sql     # 编码字典
mysql -uroot -p car_sales < sql/init.sql     # 基础数据（幂等）
```

### 2. 启动后端

```bash
cd car-sales-server
# 数据库连接走环境变量 DB_USERNAME / DB_PASSWORD，默认 root
mvn spring-boot:run
```

后端默认端口 `8080`（`application.yml`），本地开发可按需指定，例如：

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=18080"
```

### 3. 启动前端

```bash
cd car-sales-web
npm install
npm run dev
```

前端开发服务器默认 `http://localhost:5173`，通过 `vite.config.js` 将 `/api`、`/ws`、`/files` 代理到后端（目标在 `.env.development` 的 `VITE_PROXY_TARGET` 配置）。

### 默认账号

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `Admin@123` | 系统管理员 |

> 首次登录（或密码被重置后）会强制要求修改密码。

## 接口契约

| 模块 | 契约文档 |
| --- | --- |
| 认证登录 | [`docs/api/01-认证登录-接口契约.md`](docs/api/01-认证登录-接口契约.md) |
| 编码字典 | [`docs/api/02-编码字典-接口契约.md`](docs/api/02-编码字典-接口契约.md) |
| 员工管理 | [`docs/api/03-员工管理-接口契约.md`](docs/api/03-员工管理-接口契约.md) |
| 品牌车型分类 | [`docs/api/04-品牌车型分类-接口契约.md`](docs/api/04-品牌车型分类-接口契约.md) |

## 开发进度

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| 一期 | 登录权限、员工管理、品牌车型分类、车辆档案、库存入库与预警 | 🚧 进行中 |
| 二期 | 客户管理、跟进记录、销售订单全流程、合同登记 | ⬜ 未开始 |
| 三期 | 售后回访、个人中心、数据统计与报表导出、站内实时消息 | ⬜ 未开始 |

**已完成（一期部分）**：

- ✅ 认证登录（登录 / 当前用户 / 修改密码 / 续签 / 退出，含锁定与强制改密）
- ✅ 编码字典接口（`GET /api/dicts/{dictCode}`）
- ✅ 员工管理（分页 / 详情 / 新增 / 改资料 / 停用 / 调岗 / 重置密码）
- ✅ 品牌车型分类（品牌 / 车型 CRUD、启停用、库存预警阈值）
- ✅ 前端：登录页、主布局、员工管理、品牌车型、个人中心（修改密码）、首页 Dashboard

详细开发约定与业务红线见项目内的 `CLAUDE.md`。
