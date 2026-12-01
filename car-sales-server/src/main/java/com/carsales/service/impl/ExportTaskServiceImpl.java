package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.ExportStatus;
import com.carsales.common.enums.ReportType;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.config.AppProperties;
import com.carsales.dto.ExportTaskForm;
import com.carsales.dto.ExportTaskQuery;
import com.carsales.entity.ExportTask;
import com.carsales.mapper.ExportTaskMapper;
import com.carsales.service.ExportTaskService;
import com.carsales.vo.ExportTaskVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 异步导出任务服务实现（FR-10.9 / FR-10.10）。
 *
 * <p>提交与查询分离：submit 立即创建「处理中」任务并异步生成文件，前端轮询或收消息后取下载地址；
 * 权限按报表类型（FR-10.10）；同一员工处理中任务 ≤3（超限返回 5005）。</p>
 */
@Slf4j
@Service
public class ExportTaskServiceImpl extends ServiceImpl<ExportTaskMapper, ExportTask>
        implements ExportTaskService {

    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 同一员工允许并发导出的任务数上限（CLAUDE.md 2.3 / FR-10.9） */
    private static final int MAX_CONCURRENT = 3;

    private final ExportExecutor exportExecutor;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public ExportTaskServiceImpl(ExportExecutor exportExecutor,
                                 AppProperties appProperties,
                                 ObjectMapper objectMapper) {
        this.exportExecutor = exportExecutor;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExportTaskVO submit(ExportTaskForm form) {
        LoginUser user = UserContext.require();
        ReportType reportType = resolveReportType(form.getReportType());
        checkExportPermission(user, reportType);

        // 并发上限校验：同一员工处理中任务 ≤3
        Long processing = baseMapper.selectCount(new LambdaQueryWrapper<ExportTask>()
                .eq(ExportTask::getCreateBy, String.valueOf(user.getId()))
                .eq(ExportTask::getStatus, ExportStatus.PROCESSING));
        if (processing != null && processing >= MAX_CONCURRENT) {
            throw new BizException(ResultCode.EXPORT_CONCURRENCY_LIMIT);
        }

        ExportTask task = new ExportTask();
        task.setReportType(reportType.getCode());
        task.setQueryParams(toJson(form.getParams()));
        task.setStatus(ExportStatus.PROCESSING);
        this.save(task);
        log.info("提交导出任务：taskId={}, reportType={}, 操作人={}",
                task.getId(), reportType.getCode(), user.getId());

        // 事务提交后异步执行（不允许在请求线程同步生成大文件）。
        // 注意：@Async 线程若在事务提交前执行 selectById 会查不到刚插入的任务，
        // 故必须挂在 afterCommit 回调上，保证异步线程读取时数据已可见。
        Long taskId = task.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    exportExecutor.execute(taskId);
                }
            });
        } else {
            exportExecutor.execute(taskId);
        }
        return toVO(task);
    }

    @Override
    public PageResult<ExportTaskVO> pageQuery(ExportTaskQuery query) {
        LoginUser user = UserContext.require();
        LambdaQueryWrapper<ExportTask> wrapper = new LambdaQueryWrapper<ExportTask>()
                .eq(query.getStatus() != null, ExportTask::getStatus, query.getStatus())
                .eq(query.getReportType() != null && !query.getReportType().isBlank(),
                        ExportTask::getReportType, query.getReportType())
                .orderByDesc(ExportTask::getCreateTime);
        // 本人；ADMIN 可查全部
        if (!user.isAdmin()) {
            wrapper.eq(ExportTask::getCreateBy, String.valueOf(user.getId()));
        }
        IPage<ExportTask> page = this.page(Page.of(query.getPageNum(), query.getPageSize()), wrapper);
        List<ExportTaskVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), records, page.getCurrent(), page.getSize());
    }

    @Override
    public ExportTaskVO getTask(Long id) {
        ExportTask task = requireTask(id);
        checkAccess(task);
        return toVO(task);
    }

    @Override
    public Path getFile(Long id) {
        ExportTask task = requireTask(id);
        checkAccess(task);
        if (task.getStatus() != ExportStatus.SUCCESS) {
            throw new BizException(ResultCode.FILE_NOT_FOUND);
        }
        Path path = Paths.get(task.getFilePath());
        if (!Files.exists(path)) {
            throw new BizException(ResultCode.FILE_NOT_FOUND);
        }
        return path;
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private ExportTask requireTask(Long id) {
        ExportTask task = this.getById(id);
        if (task == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND);
        }
        return task;
    }

    /** 下载/查看权限：发起人或 ADMIN */
    private void checkAccess(ExportTask task) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return;
        }
        if (String.valueOf(user.getId()).equals(task.getCreateBy())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 导出权限（FR-10.10）：管理员全部；财务销售类；库存管理员库存类 */
    private void checkExportPermission(LoginUser user, ReportType reportType) {
        if (user.isAdmin()) {
            return;
        }
        boolean allowed = false;
        switch (reportType) {
            case SALES_SUMMARY:
            case BRAND_SALES:
            case MODEL_SALES:
            case SALES_BY_STAFF:
                allowed = user.getRole() == Role.FINANCE;
                break;
            case STOCK_SUMMARY:
                allowed = user.getRole() == Role.STOCK;
                break;
            case CUSTOMER_SUMMARY:
                allowed = false;
                break;
            default:
                allowed = false;
        }
        if (!allowed) {
            throw new ForbiddenException(ResultCode.ROLE_NOT_ALLOWED);
        }
    }

    private ReportType resolveReportType(String code) {
        ReportType reportType = ReportType.ofNullable(code);
        if (reportType == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的报表类型");
        }
        return reportType;
    }

    private String toJson(Object params) {
        if (params == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(params);
        } catch (Exception e) {
            return null;
        }
    }

    private ExportTaskVO toVO(ExportTask task) {
        ExportTaskVO vo = new ExportTaskVO();
        vo.setId(task.getId() == null ? null : String.valueOf(task.getId()));
        vo.setReportType(task.getReportType());
        ReportType reportType = ReportType.ofNullable(task.getReportType());
        vo.setReportTypeName(reportType == null ? null : reportType.getDesc());
        vo.setStatus(task.getStatus() == null ? null : task.getStatus().getCode());
        vo.setStatusName(task.getStatus() == null ? null : task.getStatus().getDesc());
        vo.setFileName(task.getFileName());
        vo.setFileSize(task.getFileSize());
        vo.setFailReason(task.getFailReason());
        vo.setCreateTime(task.getCreateTime() == null ? null : task.getCreateTime().format(DATETIME_FORMATTER));
        vo.setFinishTime(task.getFinishTime() == null ? null : task.getFinishTime().format(DATETIME_FORMATTER));
        return vo;
    }
}
