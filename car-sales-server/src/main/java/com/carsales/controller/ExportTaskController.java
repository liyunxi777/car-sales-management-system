package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.ExportTaskForm;
import com.carsales.dto.ExportTaskQuery;
import com.carsales.service.ExportTaskService;
import com.carsales.vo.ExportTaskVO;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.nio.file.Path;

/**
 * 异步导出接口（需求 5.10，FR-10.9 / FR-10.10）。
 *
 * <p>契约：{@code docs/api/12-异步导出-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/exportTask.js}。</p>
 */
@Validated
@RestController
@RequestMapping("/export-tasks")
public class ExportTaskController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExportTaskService exportTaskService;

    public ExportTaskController(ExportTaskService exportTaskService) {
        this.exportTaskService = exportTaskService;
    }

    /** 提交导出任务（立即返回处理中任务） */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.FINANCE, Role.STOCK})
    public Result<ExportTaskVO> submit(@Valid @RequestBody ExportTaskForm form) {
        return Result.success("导出任务已提交", exportTaskService.submit(form));
    }

    /** 分页查询导出记录（本人，ADMIN 全部） */
    @GetMapping
    @RequireRole({Role.ADMIN, Role.FINANCE, Role.STOCK})
    public Result<PageResult<ExportTaskVO>> page(@Valid ExportTaskQuery query) {
        return Result.success(exportTaskService.pageQuery(query));
    }

    /** 查询单任务状态 */
    @GetMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.FINANCE, Role.STOCK})
    public Result<ExportTaskVO> detail(@PathVariable Long id) {
        return Result.success(exportTaskService.getTask(id));
    }

    /** 下载导出文件 */
    @GetMapping("/{id}/file")
    @RequireRole({Role.ADMIN, Role.FINANCE, Role.STOCK})
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        Path path = exportTaskService.getFile(id);
        Resource resource = new FileSystemResource(path);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + path.getFileName() + "\"")
                .contentType(XLSX_MEDIA_TYPE)
                .body(resource);
    }
}
