package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 员工信息出参（登录、个人中心、员工管理共用）。
 *
 * <p><b>安全红线</b>：本 VO 永不含 {@code password}、{@code tokenVersion}、
 * {@code loginFailCount}、{@code lockUntil} 等登录安全字段——这些属于服务端内部状态，
 * 泄露会帮助攻击者判断锁定策略与令牌失效机制。Entity 不得直接暴露给 Controller
 * （CLAUDE.md 2.1），转换在 Service 完成。</p>
 *
 * <p>{@code id} 为 BIGINT，由 Jackson 全局配置序列化为字符串，前端按字符串处理，
 * 避免 JS 精度丢失（CLAUDE.md 2.9）。</p>
 */
@Getter
@Setter
public class EmployeeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 员工 ID */
    private Long id;

    /** 姓名 */
    private String name;

    /** 登录账号 */
    private String account;

    /** 角色编码：ADMIN/SALES/STOCK/FINANCE */
    private String role;

    /** 角色中文名，取字典 Role */
    private String roleName;

    /** 联系电话 */
    private String phone;

    /** 员工状态：1 在职、0 停用 */
    private Integer status;

    /** 状态中文名，取字典 EmployeeStatus */
    private String statusName;

    /** 是否需强制修改密码（true 时前端引导至个人中心改密） */
    private Boolean mustChangePwd;

    /**
     * 是否处于登录锁定期，由 {@code lockUntil > now} 计算得出。
     *
     * <p>只下发计算结果、不下发 {@code lockUntil} 本身：锁定截止时间属于服务端安全状态，
     * 暴露后攻击者可精确推算爆破窗口。管理员只需知道「锁着 / 没锁」。</p>
     */
    private Boolean locked;

    /** 备注 */
    private String remark;

    /** 最近登录时间，首次登录为 null（由 Jackson 全局格式化为 yyyy-MM-dd HH:mm:ss） */
    private LocalDateTime lastLoginTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
