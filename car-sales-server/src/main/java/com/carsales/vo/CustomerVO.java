package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户出参对象。
 *
 * <p>{@code followUps} 仅在详情接口填充（按时间倒序），列表接口不返回，避免列表页拖慢。</p>
 */
@Getter
@Setter
public class CustomerVO {

    /** 客户 ID */
    private Long id;

    /** 姓名 */
    private String name;

    /** 性别编码 */
    private Integer gender;

    /** 性别名 */
    private String genderName;

    /** 手机号 */
    private String phone;

    /** 意向品牌 ID */
    private Long intentBrandId;

    /** 意向品牌名 */
    private String intentBrandName;

    /** 意向车型 ID */
    private Long intentModelId;

    /** 意向车型名 */
    private String intentModelName;

    /** 意向等级 H/A/B/C */
    private String intentLevel;

    /** 意向等级名 */
    private String intentLevelName;

    /** 客户来源编码 */
    private Integer source;

    /** 来源名 */
    private String sourceName;

    /** 状态编码 */
    private Integer status;

    /** 状态名 */
    private String statusName;

    /** 归属销售顾问 ID */
    private Long salesId;

    /** 归属销售顾问姓名 */
    private String salesName;

    /** 下次跟进时间 */
    private LocalDateTime nextFollowTime;

    /** 成交时间 */
    private LocalDateTime dealTime;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 跟进记录列表（仅详情） */
    private List<FollowRecordVO> followUps;
}
