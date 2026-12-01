package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import java.util.Map;

/**
 * 导出任务提交入参（FR-10.9）。
 */
@Getter
@Setter
public class ExportTaskForm {

    /** 报表类型（ReportType 编码，见 6.5.2） */
    @NotBlank(message = "请选择报表类型")
    private String reportType;

    /** 导出时的筛选条件（如 startDate/endDate，Q9「导出内容与筛选一致」） */
    private Map<String, String> params;
}
