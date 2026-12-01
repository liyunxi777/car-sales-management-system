package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.ExportStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 异步导出任务，对应表 t_export_task（FR-10.9）。
 *
 * <p>提交后异步执行（@Async），文件存本地 {@code upload/export/} 目录；
 * {@code query_params} 存 JSON 字符串（导出时的筛选条件，Q9 口径）。</p>
 */
@Getter
@Setter
@TableName("t_export_task")
public class ExportTask extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 报表类型（ReportType 字符串编码） */
    private String reportType;

    /** 筛选条件（JSON 字符串） */
    private String queryParams;

    /** 任务状态（ExportStatus）：1 处理中 / 2 成功 / 3 失败 */
    private ExportStatus status;

    /** 下载文件名（含 xlsx 后缀） */
    private String fileName;

    /** 文件相对路径 */
    private String filePath;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 失败原因 */
    private String failReason;

    /** 完成时间（成功/失败） */
    private LocalDateTime finishTime;
}
