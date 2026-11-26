package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.Gender;
import com.carsales.common.enums.Role;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 员工账号，对应表 t_employee。
 *
 * <p>登录安全字段：{@code loginFailCount} 连续失败次数、{@code lockUntil} 锁定截止时间、
 * {@code mustChangePwd} 是否强制改密、{@code tokenVersion} 改密后递增使旧 token 失效。</p>
 */
@Getter
@Setter
@TableName("t_employee")
public class Employee extends BaseEntity {

    /** 员工姓名 */
    private String name;

    /** 登录账号，全局唯一 */
    private String account;

    /** BCrypt 密码哈希，禁止返回给前端 */
    private String password;

    /** 角色 */
    private Role role;

    /** 手机号 */
    private String phone;

    /** 性别 */
    private Gender gender;

    /** 在职状态：1 在职 / 0 停用 */
    private EmployeeStatus status;

    /** 强制修改密码标记：1 需要修改 */
    private Integer mustChangePwd;

    /** 连续登录失败次数 */
    private Integer loginFailCount;

    /** 锁定截止时间 */
    private LocalDateTime lockUntil;

    /** token 版本号，改密或重置后 +1 */
    private Integer tokenVersion;

    /** 最近登录时间 */
    private LocalDateTime lastLoginTime;

    /** 最近修改密码时间 */
    private LocalDateTime pwdUpdateTime;
}