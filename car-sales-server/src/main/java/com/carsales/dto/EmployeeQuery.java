package com.carsales.dto;

import com.carsales.common.enums.Role;
import lombok.Getter;
import lombok.Setter;

/**
 * 员工分页查询入参（`GET /api/employees`）。
 *
 * <p>契约见 {@code docs/api/03-员工管理-接口契约.md}。</p>
 */
@Getter
@Setter
public class EmployeeQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 姓名或账号模糊匹配，可为空 */
    private String keyword;

    /** 角色编码精确匹配（ADMIN/SALES/STOCK/FINANCE），可为空 */
    private String role;

    /** 员工状态：1 在职、0 停用，可为空 */
    private Integer status;

    /**
     * 把 role 字符串解析为枚举，非法值返回 null。
     * 供 Service 层校验使用，避免在业务代码里散落字符串比较。
     */
    public Role resolveRole() {
        return role == null || role.isBlank() ? null : Role.of(role);
    }
}
