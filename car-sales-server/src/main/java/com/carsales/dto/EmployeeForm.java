package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 员工新增/修改入参（`POST /api/employees`、`PUT /api/employees/{id}`）。
 *
 * <p>契约见 {@code docs/api/03-员工管理-接口契约.md}。</p>
 *
 * <p><b>刻意不含 password 字段</b>：新增时统一使用配置的初始密码（FR-9.1「初始密码」），
 * 修改时密码只能由本人通过 {@code POST /api/auth/change-password} 变更，
 * 或由管理员走 {@code POST /api/employees/{id}/reset-password} 重置。
 * 若在此接收密码，等于允许管理员为任意员工设定弱口令且绕过改密验证。</p>
 *
 * <p><b>刻意不含 status / role 字段</b>：这两者有独立业务语义（状态影响登录、
 * 角色影响权限），必须走 {@link EmployeePatchForm} 的 PATCH 接口，
 * 避免前端整表提交时误改权限。</p>
 *
 * <p>{@code account} 仅在新增时生效；修改时 Service 以库中原值为准，
 * 账号是登录凭证与历史数据关联键，改动会导致审计断裂。</p>
 */
@Getter
@Setter
public class EmployeeForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 姓名 */
    @NotBlank(message = "请输入员工姓名")
    @Size(max = 32, message = "姓名长度不能超过 32 个字符")
    private String name;

    /** 登录账号：字母开头，3-32 位字母/数字/下划线 */
    @NotBlank(message = "请输入登录账号")
    @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]{2,31}$",
            message = "账号须以字母开头，由 3-32 位字母、数字或下划线组成")
    private String account;

    /** 角色编码，须为 Role 枚举之一，由 Service 校验（非法值返回 2003） */
    @NotBlank(message = "请选择员工角色")
    private String role;

    /** 联系电话（CLAUDE.md 2.4 手机号正则） */
    @NotBlank(message = "请输入联系电话")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 备注 */
    @Size(max = 255, message = "备注长度不能超过 255 个字符")
    private String remark;
}
