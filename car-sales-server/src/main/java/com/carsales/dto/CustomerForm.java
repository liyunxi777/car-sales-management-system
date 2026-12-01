package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 客户新增/编辑入参（FR-3.1）。
 *
 * <p>{@code status} 刻意不含——客户状态由业务流转驱动（成交由订单收款确认写入、流失由销售标记），
 * 不允许前端直接改。{@code salesId} 仅 ADMIN 新增时可指定归属；SALES 由服务端强制为本人。</p>
 */
@Getter
@Setter
public class CustomerForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 姓名 */
    @NotBlank(message = "客户姓名不能为空")
    @Size(max = 32, message = "客户姓名不能超过 32 字")
    private String name;

    /** 性别：0 未知 / 1 男 / 2 女 */
    private Integer gender;

    /** 手机号 */
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 意向品牌 ID */
    private Long intentBrandId;

    /** 意向车型 ID */
    private Long intentModelId;

    /** 意向等级 H/A/B/C */
    private String intentLevel;

    /** 客户来源：1 门店进店 / 2 电话咨询 / 3 网络平台 / 4 老客户转介绍 / 5 车展其他 */
    private Integer source;

    /** 归属销售顾问 ID（仅 ADMIN 新增时可指定） */
    private Long salesId;

    /** 下次跟进时间（yyyy-MM-dd HH:mm:ss，可空；Service 层手动解析） */
    private String nextFollowTime;

    /** 备注 */
    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
