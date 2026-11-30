package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.EnableStatus;
import lombok.Getter;
import lombok.Setter;

/**
 * 品牌，对应表 t_brand。
 *
 * <p>唯一约束 {@code uk_brand_name (brand_name, deleted)}：未删除记录中品牌名唯一
 * （CLAUDE.md 2.5）。</p>
 *
 * <p>{@code logoPath} 为 P2 预留字段（FR-9.4），本期不做图片上传接口，
 * 仅允许传路径字符串。</p>
 */
@Getter
@Setter
@TableName("t_brand")
public class Brand extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 品牌名称，全局唯一 */
    private String brandName;

    /** Logo 相对路径（P2 预留，本期不实现上传） */
    private String logoPath;

    /** 启用状态：1 启用、0 停用 */
    private EnableStatus status;

    /** 排序号，升序展示 */
    private Integer sortNo;

    /** 备注 */
    private String remark;
}
