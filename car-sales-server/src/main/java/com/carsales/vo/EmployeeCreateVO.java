package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 新增员工出参（`POST /api/employees`）。
 *
 * <p><b>为什么不直接在 {@link EmployeeVO} 上加密码字段</b>：{@code EmployeeVO} 被登录、
 * 个人中心、员工列表多处复用，任何一处误渲染都会泄露密码。初始密码只出现在
 * 「新增成功」这一次响应里，且本接口仅 ADMIN 可调用。</p>
 *
 * <p>前端拿到后应提示管理员「请立即复制并告知员工」，且不得写入 localStorage。</p>
 */
@Getter
@Setter
public class EmployeeCreateVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 新建的员工信息 */
    private EmployeeVO employee;

    /** 初始密码明文，仅本次响应返回一次 */
    private String initialPassword;
}
