package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.Role;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 员工账号，对应表 t_employee。
 *
 * <p>登录安全字段：{@code loginFailCount} 连续失败次数、{@code lockUntil} 锁定截止时间、
 * {@code mustChangePwd} 是否强制改密、{@code tokenVersion} 改密后递增使旧 token 失效。</p>
 *
 * <p>注意：本表**不含性别字段**——需求 FR-9.1 的员工字段为
 * 「姓名、账号、密码、角色、联系电话、状态」，性别只属于客户（{@code t_customer.gender}），
 * 故实体不得声明 {@code gender}，否则 MyBatis-Plus 生成的 SQL 会引用不存在的列而报错。</p>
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

    /** 备注（对应 t_employee.remark，如「内置管理员账号」） */
    private String remark;
}