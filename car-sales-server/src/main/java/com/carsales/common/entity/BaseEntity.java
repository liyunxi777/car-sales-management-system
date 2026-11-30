package com.carsales.common.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 业务表公共字段基类（审计字段 + 逻辑删除）。
 *
 * <p>字段由 {@code MybatisPlusMetaObjectHandler} 自动填充：
 * 新增填 createBy/createTime/updateBy/updateTime/deleted；
 * 更新填 updateBy/updateTime。</p>
 */
@Getter
@Setter
public abstract class BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 创建人，对应列 {@code create_by VARCHAR(64)}。
     *
     * <p>类型必须是 String 而非 Long：审计列在全库 18 张表中统一为 VARCHAR(64)，
     * 以便容纳非登录态来源——{@code sql/init.sql} 写入 {@code 'system'} 表示初始化脚本、
     * 定时任务同理。若声明为 Long，读取这些行时 MyBatis 把 {@code "system"} 转 Long 会抛异常，
     * 导致拦截器 {@code getByIdIgnoreStatus} 直接失败（登录链路硬阻塞）。</p>
     *
     * <p>登录态下由 {@link com.carsales.config.MybatisPlusMetaObjectHandler} 填入
     * 用户 ID 的字符串形式；无登录态时留 null，不写伪数据。</p>
     */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private String createBy;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人，语义与 {@link #createBy} 一致 */
    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标记：0 正常、1 已删除，不出现在接口响应中 */
    @JsonIgnore
    @TableLogic
    @TableField(value = "deleted", fill = FieldFill.INSERT)
    private Integer deleted;
}