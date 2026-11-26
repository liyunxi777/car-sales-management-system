package com.carsales.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/**
 * 员工角色。编码为字符串，与 t_employee.role VARCHAR(16) 及字典 Role 一致。
 *
 * <p>注意：本枚举是全库唯一使用字符串编码的枚举（需求文档 6.4.1 已注明例外）。</p>
 */
@Getter
public enum Role {

    ADMIN("ADMIN", "系统管理员"),
    SALES("SALES", "销售顾问"),
    STOCK("STOCK", "库存管理员"),
    FINANCE("FINANCE", "财务人员");

    @EnumValue
    private final String code;
    private final String desc;

    Role(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static Role of(String code) {
        for (Role role : values()) {
            if (role.code.equals(code)) {
                return role;
            }
        }
        return null;
    }
}