package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 跟进记录新增入参（FR-3.5）。
 */
@Getter
@Setter
public class FollowRecordForm implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 跟进方式：1 电话 / 2 微信 / 3 到店 / 4 试驾 / 5 其他 */
    @NotNull(message = "请选择跟进方式")
    private Integer followWay;

    /** 跟进内容 */
    @NotBlank(message = "跟进内容不能为空")
    @Size(max = 1000, message = "跟进内容不能超过 1000 字")
    private String content;

    /** 跟进时间（yyyy-MM-dd HH:mm:ss，可空，默认当前；Service 层手动解析） */
    private String followTime;

    /** 约定下次跟进时间（yyyy-MM-dd HH:mm:ss，可空） */
    private String nextFollowTime;
}
