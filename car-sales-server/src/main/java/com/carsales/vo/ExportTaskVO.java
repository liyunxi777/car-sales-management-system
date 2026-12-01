package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 导出任务 VO（FR-10.9）。
 */
@Getter
@Setter
public class ExportTaskVO {

    /** 任务 ID（BIGINT 转字符串） */
    private String id;

    /** 报表类型编码（ReportType） */
    private String reportType;

    /** 报表类型中文名 */
    private String reportTypeName;

    /** 任务状态：1 处理中 / 2 成功 / 3 失败 */
    private Integer status;

    /** 状态中文名 */
    private String statusName;

    /** 下载文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 失败原因 */
    private String failReason;

    /** 创建时间 */
    private String createTime;

    /** 完成时间 */
    private String finishTime;
}
