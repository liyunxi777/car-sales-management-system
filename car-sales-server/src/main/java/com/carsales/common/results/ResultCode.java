package com.carsales.common.results;

import lombok.Getter;

/**
 * 统一业务错误码。
 *
 * <p>编号规则：</p>
 * <ul>
 *   <li>0：成功；</li>
 *   <li>10xx：认证与账号（登录、token、密码策略）；</li>
 *   <li>20xx：权限（角色、数据归属）；</li>
 *   <li>30xx：参数与数据（通用校验、唯一性冲突、引用关系）；</li>
 *   <li>40xx：业务状态（订单状态机、库存占用等业务红线）；</li>
 *   <li>50xx：系统（未知异常、文件、导出）。</li>
 * </ul>
 *
 * <p>业务级失败按 CLAUDE.md 2.3 约定返回 HTTP 200 + 本枚举的错误码；
 * 认证失败返回 HTTP 401、权限不足返回 HTTP 403。</p>
 */
@Getter
public enum ResultCode {

    // ========== 成功 ==========
    SUCCESS(0, "操作成功"),

    // ========== 10xx 认证与账号 ==========
    UNAUTHORIZED(1001, "未登录或登录已失效"),
    TOKEN_INVALID(1002, "登录凭证无效，请重新登录"),
    TOKEN_EXPIRED(1003, "登录已过期，请重新登录"),
    LOGIN_FAILED(1004, "账号或密码错误"),
    ACCOUNT_DISABLED(1005, "账号已停用，请联系管理员"),
    ACCOUNT_LOCKED(1006, "密码连续错误次数过多，请 %d 分钟后重试"),
    OLD_PASSWORD_ERROR(1007, "原密码不正确"),
    PASSWORD_SAME_AS_OLD(1008, "新密码不能与原密码相同"),
    PASSWORD_NEED_CHANGE(1009, "首次登录或密码已被重置，请先修改密码"),
    EMPLOYEE_NOT_FOUND(1010, "员工不存在"),
    LAST_ADMIN_PROTECTED(1011, "系统至少需保留一名在职管理员，不能停用或调走最后一名管理员"),
    SELF_OPERATION_DENIED(1012, "不允许对当前登录账号执行该操作"),

    // ========== 20xx 权限 ==========
    FORBIDDEN(2001, "无权限执行该操作"),
    DATA_NOT_OWNED(2002, "无权操作他人数据"),
    ROLE_NOT_ALLOWED(2003, "当前角色不允许该操作"),

    // ========== 30xx 参数与数据 ==========
    PARAM_INVALID(3001, "参数校验失败"),
    DATA_NOT_FOUND(3002, "数据不存在或已被删除"),
    DATA_EXISTS(3003, "数据已存在"),
    VIN_DUPLICATED(3004, "VIN 已存在：%s"),
    ACCOUNT_DUPLICATED(3005, "员工账号已存在"),
    PHONE_DUPLICATED(3006, "该客户手机号已存在"),
    CONTRACT_NO_DUPLICATED(3007, "合同编号已存在"),
    BRAND_NAME_DUPLICATED(3008, "品牌名称已存在"),
    MODEL_NAME_DUPLICATED(3009, "该品牌下车型名称已存在"),
    DATA_REFERENCED(3010, "数据已被引用，不能删除或修改"),
    VIN_IMMUTABLE(3011, "VIN 不允许修改"),
    BRAND_IN_USE(3012, "品牌已被车型引用，只能停用"),
    MODEL_IN_USE(3013, "车型已被车辆引用，只能停用"),
    DATA_VERSION_CONFLICT(3014, "数据已被他人修改，请刷新后重试"),
    MODEL_BRAND_LOCKED(3015, "车型已被车辆引用，不允许变更所属品牌"),
    PRICE_RANGE_INVALID(3016, "指导价区间下限不能大于上限"),
    ALERT_RANGE_INVALID(3017, "库存预警下限不能大于上限"),

    // ========== 40xx 业务状态 ==========
    ORDER_STATUS_NOT_ALLOWED(4001, "订单当前状态不允许该操作"),
    ORDER_NOT_EDITABLE(4002, "该状态的订单不可修改"),
    ORDER_AUDIT_NOT_ALLOWED(4003, "仅待审核订单可审核"),
    ORDER_REJECT_REASON_REQUIRED(4004, "驳回必须填写原因"),
    ORDER_PAYMENT_NOT_ALLOWED(4005, "仅已审核订单可收款确认"),
    ORDER_DELIVERY_NOT_ALLOWED(4006, "仅已完成且未交车的订单可登记交车"),
    ORDER_CANCEL_NOT_ALLOWED(4007, "该状态的订单不允许取消"),
    ORDER_CONTRACT_EXISTS(4008, "订单已登记合同，请先删除合同"),
    ORDER_NOT_FOUND(4009, "订单不存在"),
    VEHICLE_NOT_IN_STOCK(4010, "车辆当前不可售，请重新选择"),
    VEHICLE_SOLD_OR_RESERVED(4011, "该车辆已被其他订单占用"),
    VEHICLE_NOT_DELETABLE(4012, "已售车辆不允许删除"),
    CUSTOMER_NOT_DELETABLE(4013, "客户已关联订单，不允许删除"),
    CONTRACT_STATUS_NOT_ALLOWED(4014, "合同仅允许关联已审核或已完成的订单"),
    CONTRACT_STATUS_INVALID(4015, "合同当前状态不允许该操作"),
    STOCK_ALERT_ALREADY_HANDLED(4016, "库存预警已处理"),
    REVISIT_TASK_STATUS_NOT_ALLOWED(4017, "回访任务当前状态不允许该操作"),
    DELIVERY_DATE_REQUIRED(4018, "交车日期不能为空"),

    // ========== 50xx 系统 ==========
    SYSTEM_ERROR(5001, "系统繁忙，请稍后重试"),
    UPLOAD_TYPE_NOT_ALLOWED(5002, "仅支持 jpg/png 格式图片"),
    UPLOAD_TOO_LARGE(5003, "图片大小不能超过 2MB"),
    FILE_NOT_FOUND(5004, "文件不存在或已被清理"),
    EXPORT_CONCURRENCY_LIMIT(5005, "导出任务过多（最多 3 个），请稍后再试"),
    EXPORT_FAILED(5006, "导出失败，请重试");

    private final int code;
    private final String msg;

    ResultCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}