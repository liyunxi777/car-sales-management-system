package com.carsales.common.context;

import com.carsales.common.enums.Role;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 登录用户快照，由登录拦截器解析 token 后放入 {@link UserContext}。
 */
@Getter
@Setter
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 员工 ID */
    private Long id;

    /** 员工姓名 */
    private String name;

    /** 员工账号 */
    private String account;

    /** 角色 */
    private Role role;

    public LoginUser() {
    }

    public LoginUser(Long id, String name, String account, Role role) {
        this.id = id;
        this.name = name;
        this.account = account;
        this.role = role;
    }

    /** 是否系统管理员 */
    public boolean isAdmin() {
        return Role.ADMIN == this.role;
    }
}