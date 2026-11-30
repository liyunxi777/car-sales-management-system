package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 字典项（编码 ↔ 名称），对应表 t_dict_item。
 *
 * <p>下拉选项统一由 {@code GET /api/dicts/{dictCode}} 读取本表，
 * 禁止在前端硬编码状态名称（CLAUDE.md 2.5）。</p>
 *
 * <p>{@code value} 有意用 VARCHAR：TINYINT 类字典存数字字符串（"1"），
 * 字符串类字典存编码（"ADMIN"），CHAR(1) 类存字符（"H"），统一按字符串下发给前端。</p>
 */
@Getter
@Setter
@TableName("t_dict_item")
public class DictItem extends BaseEntity {

    /** 所属字典编码，如 OrderStatus、Role */
    private String dictCode;

    /** 编码值 */
    private String value;

    /** 中文显示名称，与 sql/dict.sql 的 name 一致 */
    private String name;

    /** 排序号，下拉框按此升序展示 */
    private Integer sortNo;

    /** 启用状态：1 启用、0 停用（停用的项不在下拉中展示，但历史数据仍可译码） */
    private Integer enabled;

    /** 备注说明 */
    private String remark;
}
