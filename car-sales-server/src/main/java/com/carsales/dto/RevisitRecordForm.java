package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 回访记录新增入参（FR-7.2）。
 *
 * <p>回访关联「已完成且已交车」的订单；{@code taskId} 可选（关联待回访任务时传入，
 * 登记后任务状态联动）。</p>
 */
@Getter
@Setter
public class RevisitRecordForm {

    /** 订单 ID（必填，须已完成且已交车） */
    @NotNull(message = "请选择订单")
    private Long orderId;

    /** 回访任务 ID（可选） */
    private Long taskId;

    /** 回访方式（FollowWay）：1~5 */
    @NotNull(message = "请选择回访方式")
    private Integer visitWay;

    /** 回访类型（VisitType）：1~4 */
    @NotNull(message = "请选择回访类型")
    private Integer visitType;

    /** 回访内容 */
    @NotBlank(message = "请填写回访内容")
    @Size(max = 1000, message = "回访内容不能超过 1000 字")
    private String content;

    /** 满意度（Satisfaction）：1~4，可为空 */
    private Integer satisfaction;

    /** 是否需跟进处理：1 是、0 否 */
    private Integer needFollow;

    /** 回访时间（yyyy-MM-dd HH:mm:ss，空则当前时间） */
    private String visitTime;
}
