package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.ExportTaskForm;
import com.carsales.dto.ExportTaskQuery;
import com.carsales.vo.ExportTaskVO;

import java.nio.file.Path;

/**
 * 异步导出任务服务（FR-10.9 / FR-10.10）。
 */
public interface ExportTaskService {

    /** 提交导出任务（立即返回处理中任务，异步生成文件） */
    ExportTaskVO submit(ExportTaskForm form);

    /** 分页查询导出记录（本人，ADMIN 全部） */
    PageResult<ExportTaskVO> pageQuery(ExportTaskQuery query);

    /** 查询单任务状态（status=2 时前端可取下载地址） */
    ExportTaskVO getTask(Long id);

    /** 校验下载权限并返回文件路径（仅发起人或 ADMIN） */
    Path getFile(Long id);
}
