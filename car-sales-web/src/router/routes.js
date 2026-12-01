import { ROLE } from '@/utils/constants'

/**
 * 路由表（含权限矩阵，需求 3.2）。
 *
 * meta 约定：
 * - `title`   菜单/面包屑/浏览器标题显示名；
 * - `icon`    Element Plus 图标名（已在 main.js 全局注册）；
 * - `roles`   允许访问的角色，**为空数组表示所有登录角色可访问**；
 * - `hidden`  不在侧边菜单展示（如详情页、个人中心）。
 *
 * 业务页面按里程碑分期落地（CLAUDE.md 1.5），未落地模块的 `component` 先指向
 * `NotImplemented` 占位组件，待对应后端接口就绪后换成真实页面即可，路由与菜单位置不变。
 * 「是否已开发」以 component 指向为准，不再另设标记，避免两处状态需手工同步。
 */

const NotImplemented = () => import('@/views/common/NotImplemented.vue')
const FollowUp = () => import('@/views/customer/followUp.vue')
const RevisitTask = () => import('@/views/revisit/task.vue')
const RevisitRecord = () => import('@/views/revisit/record.vue')
const StatisticsStock = () => import('@/views/statistics/stock.vue')
const StatisticsCustomer = () => import('@/views/statistics/customer.vue')
const MessageCenter = () => import('@/views/messages/index.vue')
const ExportTasks = () => import('@/views/export/tasks.vue')

export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', hidden: true }
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: () => import('@/views/error/403.vue'),
    meta: { title: '无权限', hidden: true }
  },
  {
    path: '/404',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在', hidden: true }
  }
]

/** 主布局下的业务路由 */
export const layoutRoutes = [
  {
    path: '/',
    component: () => import('@/layout/index.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled', roles: [] }
      },

      // ---------- 车辆与库存 ----------
      {
        path: 'vehicle',
        name: 'Vehicle',
        redirect: '/vehicle/list',
        meta: { title: '车辆管理', icon: 'Van', roles: [] },
        children: [
          {
            path: 'list',
            name: 'VehicleList',
            component: () => import('@/views/vehicle/index.vue'),
            // 矩阵：车辆档案 ADMIN 增/改/删/查，SALES 查，STOCK 增/改/查，FINANCE 查
            meta: { title: '车辆档案', roles: [] }
          },
          {
            path: 'stock-in',
            name: 'VehicleStockIn',
            component: () => import('@/views/vehicle/index.vue'),
            // 新车入库：仅 ADMIN 与 STOCK（FR-5.9 / 4.4）
            meta: { title: '新车入库', roles: [ROLE.ADMIN, ROLE.STOCK] }
          },
          {
            path: 'stock',
            name: 'StockOverview',
            component: () => import('@/views/vehicle/index.vue'),
            // 库存查询：四角色均可查
            meta: { title: '库存查询', roles: [] }
          },
          {
            // 绝对路径：与 sql/dict.sql 中 BizType.VEHICLE_MODEL 的跳转目标
            // `/stock/alert?modelId=` 严格一致，否则库存预警消息点击跳转会 404
            path: '/stock/alert',
            name: 'StockAlert',
            component: () => import('@/views/vehicle/alert.vue'),
            // 库存预警：ADMIN/STOCK 可处理，SALES/FINANCE 只读（矩阵「库存查询/预警」）
            meta: { title: '库存预警', roles: [] }
          }
        ]
      },

      // ---------- 客户 ----------
      {
        path: 'customer',
        name: 'Customer',
        redirect: '/customer/list',
        meta: { title: '客户管理', icon: 'User', roles: [] },
        children: [
          {
            path: 'list',
            name: 'CustomerList',
            component: () => import('@/views/customer/index.vue'),
            // 客户档案：ADMIN 全部，SALES 本人，STOCK/FINANCE 只读
            meta: { title: '客户档案', roles: [] }
          },
          {
            path: ':id',
            name: 'CustomerDetail',
            component: NotImplemented,
            // 消息跳转目标（BizType.CUSTOMER → /customer/{id}）
            meta: { title: '客户详情', roles: [], hidden: true }
          },
          {
            path: 'follow-up',
            name: 'FollowUp',
            component: FollowUp,
            // 跟进记录：矩阵中 STOCK 为「—」，不开放
            meta: {
              title: '跟进记录',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
            }
          }
        ]
      },

      // ---------- 销售 ----------
      {
        path: 'order',
        name: 'Order',
        redirect: '/order/list',
        meta: {
          title: '销售管理',
          icon: 'Document',
          // 销售订单/合同：STOCK 全部为「—」
          roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
        },
        children: [
          {
            path: 'list',
            name: 'OrderList',
            component: () => import('@/views/order/index.vue'),
            meta: {
              title: '销售订单',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
            }
          },
          {
            path: ':id',
            name: 'OrderDetail',
            component: () => import('@/views/order/index.vue'),
            // 消息跳转目标（BizType.SALES_ORDER → /order/{id}）
            meta: {
              title: '订单详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true
            }
          },
          {
            path: 'audit',
            name: 'OrderAudit',
            component: () => import('@/views/order/index.vue'),
            // 订单审核为管理员专属（CLAUDE.md 1.4）
            meta: { title: '订单审核', roles: [ROLE.ADMIN] }
          },
          {
            path: '/contract/list',
            name: 'ContractList',
            component: () => import('@/views/contract/index.vue'),
            meta: {
              title: '购车合同',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
            }
          },
          {
            path: '/contract/:id',
            name: 'ContractDetail',
            component: () => import('@/views/contract/index.vue'),
            // 消息跳转目标（BizType.CONTRACT → /contract/{id}）
            meta: {
              title: '合同详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true
            }
          }
        ]
      },

      // ---------- 售后回访 ----------
      {
        path: 'revisit',
        name: 'Revisit',
        redirect: '/revisit/task',
        meta: {
          title: '售后回访',
          icon: 'Service',
          roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
        },
        children: [
          {
            path: 'task',
            name: 'RevisitTask',
            component: RevisitTask,
            meta: {
              title: '回访任务',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
            }
          },
          {
            path: 'task/:id',
            name: 'RevisitTaskDetail',
            component: RevisitTask,
            // 消息跳转目标（BizType.REVISIT_TASK → /revisit/task/{id}）
            meta: {
              title: '回访任务详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true
            }
          },
          {
            path: 'record',
            name: 'RevisitRecord',
            component: RevisitRecord,
            meta: {
              title: '回访记录',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE]
            }
          }
        ]
      },

      // ---------- 统计与导出 ----------
      {
        path: 'statistics',
        name: 'Statistics',
        // 销售统计已移至首页展示，此处默认落点为三类角色均可访问的「导出记录」
        redirect: '/export/tasks',
        meta: {
          title: '数据统计',
          icon: 'TrendCharts',
          // SALES 不开放统计面板（CLAUDE.md 1.4）
          roles: [ROLE.ADMIN, ROLE.STOCK, ROLE.FINANCE]
        },
        children: [
          {
            path: 'stock',
            name: 'StatisticsStock',
            component: StatisticsStock,
            // 库存统计：ADMIN + STOCK（FR-10.5）
            meta: { title: '库存统计', roles: [ROLE.ADMIN, ROLE.STOCK] }
          },
          {
            path: 'customer',
            name: 'StatisticsCustomer',
            component: StatisticsCustomer,
            // 客户统计：仅 ADMIN（FR-10.6~10.8）
            meta: { title: '客户统计', roles: [ROLE.ADMIN] }
          },
          {
            path: '/export/tasks',
            name: 'ExportTasks',
            component: ExportTasks,
            // 导出记录：FR-10.10 可导出的三类角色，SALES 不开放
            meta: {
              title: '导出记录',
              roles: [ROLE.ADMIN, ROLE.STOCK, ROLE.FINANCE]
            }
          }
        ]
      },

      // ---------- 系统管理 ----------
      {
        path: 'system',
        name: 'System',
        redirect: '/system/employee',
        meta: { title: '系统管理', icon: 'Setting', roles: [] },
        children: [
          {
            path: 'employee',
            name: 'Employee',
            component: () => import('@/views/system/employee/index.vue'),
            // 员工管理为管理员专属（CLAUDE.md 1.4）
            meta: { title: '员工管理', roles: [ROLE.ADMIN] }
          },
          {
            path: 'basic',
            name: 'BasicData',
            component: () => import('@/views/system/basic/index.vue'),
            // 品牌/车型：ADMIN 增/改/删/查，其余角色只读
            meta: { title: '品牌车型', roles: [] }
          }
        ]
      },

      // ---------- 消息与个人中心 ----------
      {
        path: 'messages',
        name: 'MessageCenter',
        component: MessageCenter,
        // 四类角色均可访问（需求 5.11）
        meta: { title: '消息中心', icon: 'ChatDotRound', roles: [] }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心', icon: 'UserFilled', roles: [], hidden: true }
      }
    ]
  }
]

/** 兜底：未匹配路由跳 404，须放在路由表末尾 */
export const notFoundRoute = {
  path: '/:pathMatch(.*)*',
  redirect: '/404',
  meta: { hidden: true }
}
