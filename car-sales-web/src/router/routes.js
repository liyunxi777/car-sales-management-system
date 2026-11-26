import { ROLE } from '@/utils/constants'

/**
 * 路由表（含权限矩阵，需求 3.2）。
 *
 * meta 约定：
 * - `title`   菜单/面包屑/浏览器标题显示名；
 * - `icon`    Element Plus 图标名（已在 main.js 全局注册）；
 * - `roles`   允许访问的角色，**为空数组表示所有登录角色可访问**；
 * - `hidden`  不在侧边菜单展示（如详情页、个人中心）；
 * - `external` 占位标记：true 表示该模块页面尚未开发，统一渲染 NotImplemented。
 *
 * 业务页面按里程碑分期落地（CLAUDE.md 1.5），未落地模块的路由先占位，
 * 待对应后端接口就绪后把 component 换成真实页面即可，路由与菜单位置不变。
 */

const NotImplemented = () => import('@/views/common/NotImplemented.vue')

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
        component: NotImplemented,
        meta: { title: '首页', icon: 'HomeFilled', roles: [], external: true }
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
            component: NotImplemented,
            // 矩阵：车辆档案 ADMIN 增/改/删/查，SALES 查，STOCK 增/改/查，FINANCE 查
            meta: { title: '车辆档案', roles: [], external: true }
          },
          {
            path: 'stock-in',
            name: 'VehicleStockIn',
            component: NotImplemented,
            // 新车入库：仅 ADMIN 与 STOCK（FR-5.9 / 4.4）
            meta: { title: '新车入库', roles: [ROLE.ADMIN, ROLE.STOCK], external: true }
          },
          {
            path: 'stock',
            name: 'StockOverview',
            component: NotImplemented,
            // 库存查询：四角色均可查
            meta: { title: '库存查询', roles: [], external: true }
          },
          {
            // 绝对路径：与 sql/dict.sql 中 BizType.VEHICLE_MODEL 的跳转目标
            // `/stock/alert?modelId=` 严格一致，否则库存预警消息点击跳转会 404
            path: '/stock/alert',
            name: 'StockAlert',
            component: NotImplemented,
            // 库存预警：ADMIN/STOCK 可处理，SALES/FINANCE 只读（矩阵「库存查询/预警」）
            meta: { title: '库存预警', roles: [], external: true }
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
            component: NotImplemented,
            // 客户档案：ADMIN 全部，SALES 本人，STOCK/FINANCE 只读
            meta: { title: '客户档案', roles: [], external: true }
          },
          {
            path: ':id',
            name: 'CustomerDetail',
            component: NotImplemented,
            // 消息跳转目标（BizType.CUSTOMER → /customer/{id}）
            meta: { title: '客户详情', roles: [], hidden: true, external: true }
          },
          {
            path: 'follow-up',
            name: 'FollowUp',
            component: NotImplemented,
            // 跟进记录：矩阵中 STOCK 为「—」，不开放
            meta: {
              title: '跟进记录',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              external: true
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
            component: NotImplemented,
            meta: {
              title: '销售订单',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              external: true
            }
          },
          {
            path: ':id',
            name: 'OrderDetail',
            component: NotImplemented,
            // 消息跳转目标（BizType.SALES_ORDER → /order/{id}）
            meta: {
              title: '订单详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true,
              external: true
            }
          },
          {
            path: 'audit',
            name: 'OrderAudit',
            component: NotImplemented,
            // 订单审核为管理员专属（CLAUDE.md 1.4）
            meta: { title: '订单审核', roles: [ROLE.ADMIN], external: true }
          },
          {
            path: '/contract/list',
            name: 'ContractList',
            component: NotImplemented,
            meta: {
              title: '购车合同',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              external: true
            }
          },
          {
            path: '/contract/:id',
            name: 'ContractDetail',
            component: NotImplemented,
            // 消息跳转目标（BizType.CONTRACT → /contract/{id}）
            meta: {
              title: '合同详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true,
              external: true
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
            component: NotImplemented,
            meta: {
              title: '回访任务',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              external: true
            }
          },
          {
            path: 'task/:id',
            name: 'RevisitTaskDetail',
            component: NotImplemented,
            // 消息跳转目标（BizType.REVISIT_TASK → /revisit/task/{id}）
            meta: {
              title: '回访任务详情',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              hidden: true,
              external: true
            }
          },
          {
            path: 'record',
            name: 'RevisitRecord',
            component: NotImplemented,
            meta: {
              title: '回访记录',
              roles: [ROLE.ADMIN, ROLE.SALES, ROLE.FINANCE],
              external: true
            }
          }
        ]
      },

      // ---------- 统计与导出 ----------
      {
        path: 'statistics',
        name: 'Statistics',
        redirect: '/statistics/sales',
        meta: {
          title: '数据统计',
          icon: 'TrendCharts',
          // SALES 不开放统计面板（CLAUDE.md 1.4）
          roles: [ROLE.ADMIN, ROLE.STOCK, ROLE.FINANCE]
        },
        children: [
          {
            path: 'sales',
            name: 'StatisticsSales',
            component: NotImplemented,
            // 销售/财务统计：ADMIN + FINANCE（FR-10.1~10.4）
            meta: { title: '销售统计', roles: [ROLE.ADMIN, ROLE.FINANCE], external: true }
          },
          {
            path: 'stock',
            name: 'StatisticsStock',
            component: NotImplemented,
            // 库存统计：ADMIN + STOCK（FR-10.5）
            meta: { title: '库存统计', roles: [ROLE.ADMIN, ROLE.STOCK], external: true }
          },
          {
            path: 'customer',
            name: 'StatisticsCustomer',
            component: NotImplemented,
            // 客户统计：仅 ADMIN（FR-10.6~10.8）
            meta: { title: '客户统计', roles: [ROLE.ADMIN], external: true }
          },
          {
            path: '/export/tasks',
            name: 'ExportTasks',
            component: NotImplemented,
            // 导出记录：FR-10.10 可导出的三类角色，SALES 不开放
            meta: {
              title: '导出记录',
              roles: [ROLE.ADMIN, ROLE.STOCK, ROLE.FINANCE],
              external: true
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
            component: NotImplemented,
            // 员工管理为管理员专属（CLAUDE.md 1.4）
            meta: { title: '员工管理', roles: [ROLE.ADMIN], external: true }
          },
          {
            path: 'basic',
            name: 'BasicData',
            component: NotImplemented,
            // 品牌/车型：ADMIN 增/改/删/查，其余角色只读
            meta: { title: '品牌车型', roles: [], external: true }
          }
        ]
      },

      // ---------- 消息与个人中心 ----------
      {
        path: 'messages',
        name: 'MessageCenter',
        component: NotImplemented,
        // 四类角色均可访问（需求 5.11）
        meta: { title: '消息中心', icon: 'ChatDotRound', roles: [], external: true }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: NotImplemented,
        meta: { title: '个人中心', icon: 'UserFilled', roles: [], hidden: true, external: true }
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
