package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carsales.common.enums.ExportStatus;
import com.carsales.config.AppProperties;
import com.carsales.entity.ExportTask;
import com.carsales.mapper.ExportTaskMapper;
import com.carsales.service.ExportFileCleanupService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 导出文件到期清理实现（FR-10.9）。
 *
 * <p>按 {@code app.export.retention-days}（默认 7 天）筛选已成功且完成时间早于截止时间的任务，
 * 删除其磁盘文件；任务记录保留，下载接口在文件缺失时返回 5004。
 * 单文件失败只记日志，不中断其余文件清理。</p>
 */
@Slf4j
@Service
public class ExportFileCleanupServiceImpl implements ExportFileCleanupService {

    private final ExportTaskMapper exportTaskMapper;
    private final AppProperties appProperties;

    public ExportFileCleanupServiceImpl(ExportTaskMapper exportTaskMapper, AppProperties appProperties) {
        this.exportTaskMapper = exportTaskMapper;
        this.appProperties = appProperties;
    }

    /** 定时入口：cron 可在 app.export.cleanup-cron 覆盖（默认每天 03:30） */
    @Scheduled(cron = "${app.export.cleanup-cron:0 30 3 * * ?}")
    public void scheduledClean() {
        cleanExpiredFiles();
    }

    @Override
    public int cleanExpiredFiles() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(appProperties.getExport().getRetentionDays());
        List<ExportTask> expiredTasks = exportTaskMapper.selectList(new LambdaQueryWrapper<ExportTask>()
                .eq(ExportTask::getStatus, ExportStatus.SUCCESS)
                .isNotNull(ExportTask::getFilePath)
                .lt(ExportTask::getFinishTime, cutoff));

        // 只允许删除导出目录内的文件：file_path 属内部数据，仍做一次越界防御，避免配置错误时误删
        Path exportDir = Paths.get(appProperties.getUpload().getPath(), "export")
                .toAbsolutePath().normalize();

        int removed = 0;
        for (ExportTask task : expiredTasks) {
            try {
                Path file = Paths.get(task.getFilePath()).toAbsolutePath().normalize();
                if (!file.startsWith(exportDir)) {
                    log.warn("跳过导出目录之外的文件：taskId={}, file={}", task.getId(), file);
                    continue;
                }
                if (Files.deleteIfExists(file)) {
                    removed++;
                    log.info("导出文件已到期清理：taskId={}, file={}", task.getId(), file.getFileName());
                }
            } catch (Exception e) {
                log.warn("导出文件清理失败：taskId={}, file={}", task.getId(), task.getFilePath(), e);
            }
        }
        if (removed > 0) {
            log.info("导出文件到期清理完成：清理 {} 个文件（保留期 {} 天）",
                    removed, appProperties.getExport().getRetentionDays());
        }
        return removed;
    }
}
