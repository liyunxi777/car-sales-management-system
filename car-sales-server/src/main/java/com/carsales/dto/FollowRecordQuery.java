package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 跟进记录分页查询入参（独立跟进记录页，需求 3.2 矩阵 / FR-3.5）。
 *
 * <p>权限：ADMIN 查全部；SALES 仅本人（Service 层强制覆盖 salesId）；FINANCE 只读全部；
 * STOCK 无权限（Controller 拦截）。</p>
 */
@Getter
@Setter
public class FollowRecordQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 客户姓名/电话关键字（模糊） */
    private String keyword;

    /** 跟进方式：1 电话 / 2 微信 / 3 到店 / 4 试驾 / 5 其他 */
    private Integer followWay;

    /** 跟进人员工 ID（ADMIN/FINANCE 筛选用） */
    private Long salesId;

    /** 跟进时间起（yyyy-MM-dd） */
    private String followTimeStart;

    /** 跟进时间止（yyyy-MM-dd） */
    private String followTimeEnd;
}
