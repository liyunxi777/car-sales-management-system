package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 品牌新增/修改入参（FR-9.4）。
 *
 * <p><b>刻意不含 status 字段</b>：新建时服务端固定写「启用」，停用须走
 * {@code PATCH} 独立动作，避免整表提交误改（见契约 §四.5）。</p>
 *
 * <p>{@code logoPath} 为 P2 预留：本期只接受路径字符串，不开发图片上传接口。</p>
 */
@Getter
@Setter
public class BrandForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 品牌名称，全局唯一 */
    @NotBlank(message = "请输入品牌名称")
    @Size(max = 64, message = "品牌名称长度不能超过 64 个字符")
    private String brandName;

    /** 排序号，升序展示；缺省 0 */
    @Min(value = 0, message = "排序号不能为负数")
    private Integer sortNo;

    /** 备注 */
    @Size(max = 255, message = "备注长度不能超过 255 个字符")
    private String remark;

    /** Logo 相对路径（P2 预留，本期不做上传） */
    @Size(max = 255, message = "Logo 路径长度不能超过 255 个字符")
    private String logoPath;
}
