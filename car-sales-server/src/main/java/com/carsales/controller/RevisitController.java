package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.RevisitRecordForm;
import com.carsales.dto.RevisitRecordQuery;
import com.carsales.dto.RevisitTaskQuery;
import com.carsales.service.RevisitService;
import com.carsales.vo.RevisitRecordVO;
import com.carsales.vo.RevisitTaskVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 售后回访接口（需求 5.7，FR-7.1 ~ FR-7.5）。
 *
 * <p>契约：{@code docs/api/09-售后回访-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/revisit.js}。</p>
 *
 * <p>角色维度在方法级 {@code @RequireRole} 声明；数据归属（SALES 本人）在 Service 层校验。
 * STOCK 无回访权限（需求 3.2 矩阵）。</p>
 */
@Validated
@RestController
@RequestMapping("/revisits")
public class RevisitController {

    private final RevisitService revisitService;

    public RevisitController(RevisitService revisitService) {
        this.revisitService = revisitService;
    }

    /** 分页查询回访任务（ADMIN/FINANCE 全部，SALES 本人） */
    @GetMapping("/tasks")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<PageResult<RevisitTaskVO>> taskPage(@Valid RevisitTaskQuery query) {
        return Result.success(revisitService.pageTasks(query));
    }

    /** 回访任务详情（含回访记录列表） */
    @GetMapping("/tasks/{id}")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<RevisitTaskVO> taskDetail(@PathVariable Long id) {
        return Result.success(revisitService.getTaskDetail(id));
    }

    /** 关闭回访任务（已回访待关闭 → 已关闭） */
    @PostMapping("/tasks/{id}/close")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<Void> closeTask(@PathVariable Long id) {
        revisitService.closeTask(id);
        return Result.success("任务已关闭", null);
    }

    /** 分页查询回访记录（ADMIN/FINANCE 全部，SALES 本人） */
    @GetMapping("/records")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<PageResult<RevisitRecordVO>> recordPage(@Valid RevisitRecordQuery query) {
        return Result.success(revisitService.pageRecords(query));
    }

    /** 登记回访（FR-7.2） */
    @PostMapping("/records")
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<RevisitRecordVO> addRecord(@Valid @RequestBody RevisitRecordForm form) {
        return Result.success("回访已登记", revisitService.addRecord(form));
    }
}
