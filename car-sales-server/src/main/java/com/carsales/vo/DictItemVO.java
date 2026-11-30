package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 字典项出参（`GET /api/dicts/{dictCode}`）。
 *
 * <p>前端下拉框与编码译名统一取本结构，禁止在前端硬编码状态名称
 * （CLAUDE.md 2.5）。字段名与 {@code t_dict_item} 列一一对应。</p>
 */
@Getter
@Setter
public class DictItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 编码值。TINYINT 类字典存数字字符串（如 "1"），字符串类存编码（如 "ADMIN"） */
    private String value;

    /** 中文显示名称，与 sql/dict.sql 的 name 一致 */
    private String name;

    /** 排序号，前端按此升序展示 */
    private Integer sortNo;

    /** 备注说明（如 0 值语义、文档引用），可为 null */
    private String remark;
}
