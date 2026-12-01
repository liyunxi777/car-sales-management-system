/**
 * 全局常量。
 *
 * 与后端 `common/enums` 及 `sql/dict.sql` 的 `dict_code` 一一对应；
 * 前端只在此处定义一次，禁止在页面里散落字符串字面量（CLAUDE.md 2.7 / 需求 6.5）。
 */

/** 角色编码（对应 Role 枚举） */
export const ROLE = {
  ADMIN: 'ADMIN',
  SALES: 'SALES',
  STOCK: 'STOCK',
  FINANCE: 'FINANCE'
}

/** 角色中文名，用于菜单外的展示场景；下拉/标签仍优先取字典接口 */
export const ROLE_NAME = {
  [ROLE.ADMIN]: '系统管理员',
  [ROLE.SALES]: '销售顾问',
  [ROLE.STOCK]: '库存管理员',
  [ROLE.FINANCE]: '财务人员'
}

/**
 * 字典编码（= 后端枚举类名），统一走 `GET /api/dicts/{dictCode}`。
 * 新增枚举时必须同时改 `sql/dict.sql` 与此处（CLAUDE.md 2.5）。
 */
export const DICT_CODE = {
  ROLE: 'Role',
  GENDER: 'Gender',
  EMPLOYEE_STATUS: 'EmployeeStatus',
  ENABLE_STATUS: 'EnableStatus',
  VEHICLE_STATUS: 'VehicleStatus',
  FUEL_TYPE: 'FuelType',
  GEARBOX_TYPE: 'GearboxType',
  CUSTOMER_SOURCE: 'CustomerSource',
  INTENT_LEVEL: 'IntentLevel',
  CUSTOMER_STATUS: 'CustomerStatus',
  FOLLOW_WAY: 'FollowWay',
  ORDER_STATUS: 'OrderStatus',
  ORDER_ACTION: 'OrderAction',
  AUDIT_RESULT: 'AuditResult',
  CONTRACT_STATUS: 'ContractStatus',
  VISIT_TYPE: 'VisitType',
  SATISFACTION: 'Satisfaction',
  VISIT_TASK_STATUS: 'VisitTaskStatus',
  ALERT_TYPE: 'AlertType',
  ALERT_HANDLE_STATUS: 'AlertHandleStatus',
  STOCK_CHANGE_REASON: 'StockChangeReason',
  READ_STATUS: 'ReadStatus',
  EXPORT_STATUS: 'ExportStatus',
  EVENT_TYPE: 'EventType',
  BIZ_TYPE: 'BizType',
  REPORT_TYPE: 'ReportType'
}

/**
 * 站内消息事件类型（需求 6.5，共 9 项）。
 * 服务端以字符串编码下发，前端据此映射图标与跳转路径。
 */
export const EVENT_TYPE = {
  ORDER_PENDING_AUDIT: 'ORDER_PENDING_AUDIT',
  ORDER_AUDITED: 'ORDER_AUDITED',
  ORDER_REJECTED: 'ORDER_REJECTED',
  ORDER_CANCELED: 'ORDER_CANCELED',
  PAYMENT_CONFIRMED: 'PAYMENT_CONFIRMED',
  DELIVERY_REGISTERED: 'DELIVERY_REGISTERED',
  REVISIT_TASK_CREATED: 'REVISIT_TASK_CREATED',
  FOLLOW_UP_DUE: 'FOLLOW_UP_DUE',
  STOCK_ALERT: 'STOCK_ALERT'
}

/** 事件类型 → Element Plus 图标名（铃铛面板与消息中心共用） */
export const EVENT_ICON = {
  [EVENT_TYPE.ORDER_PENDING_AUDIT]: 'Clock',
  [EVENT_TYPE.ORDER_AUDITED]: 'CircleCheck',
  [EVENT_TYPE.ORDER_REJECTED]: 'CircleClose',
  [EVENT_TYPE.ORDER_CANCELED]: 'RemoveFilled',
  [EVENT_TYPE.PAYMENT_CONFIRMED]: 'Money',
  [EVENT_TYPE.DELIVERY_REGISTERED]: 'Van',
  [EVENT_TYPE.REVISIT_TASK_CREATED]: 'Bell',
  [EVENT_TYPE.FOLLOW_UP_DUE]: 'AlarmClock',
  [EVENT_TYPE.STOCK_ALERT]: 'WarningFilled'
}

/** 事件类型 → 标签样式 */
export const EVENT_TAG_TYPE = {
  [EVENT_TYPE.ORDER_PENDING_AUDIT]: 'warning',
  [EVENT_TYPE.ORDER_AUDITED]: 'success',
  [EVENT_TYPE.ORDER_REJECTED]: 'danger',
  [EVENT_TYPE.ORDER_CANCELED]: 'info',
  [EVENT_TYPE.PAYMENT_CONFIRMED]: 'success',
  [EVENT_TYPE.DELIVERY_REGISTERED]: 'primary',
  [EVENT_TYPE.REVISIT_TASK_CREATED]: 'primary',
  [EVENT_TYPE.FOLLOW_UP_DUE]: 'warning',
  [EVENT_TYPE.STOCK_ALERT]: 'danger'
}

/** 关联业务类型（需求 6.5.1），决定消息点击后的跳转路由 */
export const BIZ_TYPE = {
  SALES_ORDER: 'SALES_ORDER',
  CUSTOMER: 'CUSTOMER',
  VEHICLE_MODEL: 'VEHICLE_MODEL',
  CONTRACT: 'CONTRACT',
  REVISIT_TASK: 'REVISIT_TASK'
}

/**
 * 业务类型 → 跳转路由生成器。
 * 路径与 `sql/dict.sql` 中 BizType 的 remark 保持一致；
 * 对应业务页面尚未开发时返回 null，由调用方提示「功能未开放」而不是跳空白页。
 */
export const BIZ_ROUTE = {
  [BIZ_TYPE.SALES_ORDER]: bizId => ({ path: `/order/${bizId}` }),
  [BIZ_TYPE.CUSTOMER]: bizId => ({ path: `/customer/${bizId}` }),
  [BIZ_TYPE.VEHICLE_MODEL]: bizId => ({ path: '/stock/alert', query: { modelId: bizId } }),
  [BIZ_TYPE.CONTRACT]: bizId => ({ path: `/contract/${bizId}` }),
  [BIZ_TYPE.REVISIT_TASK]: bizId => ({ path: `/revisit/task/${bizId}` })
}

/** 导出报表类型（需求 6.5.2） */
export const REPORT_TYPE = {
  SALES_SUMMARY: 'SALES_SUMMARY',
  BRAND_SALES: 'BRAND_SALES',
  MODEL_SALES: 'MODEL_SALES',
  SALES_BY_STAFF: 'SALES_BY_STAFF',
  CUSTOMER_SUMMARY: 'CUSTOMER_SUMMARY',
  STOCK_SUMMARY: 'STOCK_SUMMARY'
}

/** WebSocket 心跳载荷，与服务端约定的保活帧 */
export const WS_HEARTBEAT_PAYLOAD = 'ping'

/** 业务码：0 成功（对应后端 ResultCode.SUCCESS） */
export const CODE_SUCCESS = 0

/** 未登录/令牌失效业务码，收到后清除登录态跳登录页 */
export const CODE_UNAUTHORIZED = [1001, 1002, 1003]
