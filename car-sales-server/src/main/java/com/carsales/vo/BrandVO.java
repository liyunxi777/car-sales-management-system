package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 品牌出参（FR-9.4）。契约见 docs/api/04-品牌车型分类-接口契约.md §三。
 */
@Getter
@Setter
public class BrandVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 品牌 ID */
    private Long id;

    /** 品牌名称 */
    private String brandName;

    /** Logo 相对路径（P2 预留），可为 null */
    private String logoPath;

    /** 启用状态：1 启用、0 停用 */
    private Integer status;

    /** 状态中文名，取字典 EnableStatus */
    private String statusName;

    /** 排序号 */
    private Integer sortNo;

    /** 备注，可为 null */
    private String remark;

    /**
     * 该品牌下未删除车型数。
     *
     * <p>下发理由：前端据此禁用「删除」按钮（契约 §四.7 规定品牌下有车型即拒绝删除），
     * 避免用户点了才收到 3012 错误。</p>
     */
    private Integer modelCount;

    /** 创建时间 */
    private LocalDateTime createTime;
}
