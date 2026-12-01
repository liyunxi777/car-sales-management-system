package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 导出任务分页查询入参。
 */
@Getter
@Setter
public class ExportTaskQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    /** 任务状态：1 处理中 / 2 成功 / 3 失败 */
    private Integer status;

    /** 报表类型（ReportType 编码） */
    private String reportType;
}
