package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.io.Serializable;

/**
 * 员工部分修改入参（`PATCH /api/employees/{id}`），对应 CLAUDE.md 2.3 的
 * 「部分修改 PATCH」示例——仅改状态/角色字段。
 *
 * <p>契约见 {@code docs/api/03-员工管理-接口契约.md}。</p>
 *
 * <p>两个字段都可选，但<b>至少传一个</b>，否则返回 3001（由 Service 校验）。</p>
 */
@Getter
@Setter
public class EmployeePatchForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 员工状态：1 在职、0 停用；null 表示不修改该字段 */
    @Min(value = 0, message = "状态只能为 0（停用）或 1（在职）")
    @Max(value = 1, message = "状态只能为 0（停用）或 1（在职）")
    private Integer status;

    /** 角色编码；null 表示不修改该字段。合法值由 Service 校验 */
    private String role;

    /** 是否请求了任一字段修改 */
    public boolean isEmpty() {
        return status == null && (role == null || role.isBlank());
    }
}
