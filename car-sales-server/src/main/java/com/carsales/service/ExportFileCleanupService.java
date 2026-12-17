package com.carsales.service;

/**
 * 导出文件到期清理服务（FR-10.9「导出文件保留期限到期自动清理」）。
 */
public interface ExportFileCleanupService {

    /**
     * 清理超过 {@code app.export.retention-days} 保留期的导出文件。
     *
     * <p>只删除磁盘文件，保留 {@code t_export_task} 记录用于审计；任务记录中的
     * {@code file_path} 保持原值，下载接口按文件不存在返回 5004「文件不存在或已被清理」。
     * 仅处理位于上传目录 {@code export/} 之内的文件，避免误删其他路径。</p>
     *
     * @return 实际删除的文件数
     */
    int cleanExpiredFiles();
}
