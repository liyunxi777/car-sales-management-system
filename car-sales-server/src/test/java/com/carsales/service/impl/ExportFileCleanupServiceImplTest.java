package com.carsales.service.impl;

import com.carsales.config.AppProperties;
import com.carsales.entity.ExportTask;
import com.carsales.mapper.ExportTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 导出文件到期清理测试（FR-10.9）。
 *
 * <p>以临时目录模拟 upload/export：覆盖超期文件被删、越界路径不删、
 * 已缺失文件不报错、缺失项不影响同批其余文件。</p>
 */
@ExtendWith(MockitoExtension.class)
class ExportFileCleanupServiceImplTest {

    @TempDir
    Path tempDir;

    @Mock
    private ExportTaskMapper exportTaskMapper;

    private AppProperties appProperties;

    private ExportFileCleanupServiceImpl service;

    private Path exportDir;

    @BeforeEach
    void setUp() throws Exception {
        appProperties = new AppProperties();
        appProperties.getUpload().setPath(tempDir.toString());
        exportDir = tempDir.resolve("export");
        Files.createDirectories(exportDir);
        service = new ExportFileCleanupServiceImpl(exportTaskMapper, appProperties);
    }

    private ExportTask task(Long id, Path file) {
        ExportTask task = new ExportTask();
        task.setId(id);
        task.setFilePath(file.toAbsolutePath().toString());
        return task;
    }

    @Test
    @DisplayName("删除导出目录内的超期文件并返回删除数量")
    void deletesExpiredFilesInExportDir() throws Exception {
        Path oldFile = exportDir.resolve("sales_old.xlsx");
        Files.writeString(oldFile, "old");
        when(exportTaskMapper.selectList(any())).thenReturn(List.of(task(1L, oldFile)));

        int removed = service.cleanExpiredFiles();

        assertEquals(1, removed);
        assertFalse(Files.exists(oldFile));
    }

    @Test
    @DisplayName("导出目录之外的路径不删除")
    void skipsFileOutsideExportDir() throws Exception {
        Path outside = tempDir.resolve("outside.xlsx");
        Files.writeString(outside, "keep");
        when(exportTaskMapper.selectList(any())).thenReturn(List.of(task(2L, outside)));

        int removed = service.cleanExpiredFiles();

        assertEquals(0, removed);
        assertTrue(Files.exists(outside));
    }

    @Test
    @DisplayName("文件已不存在时不报错；同批其他超期文件仍被清理")
    void handlesMissingFileAndContinues() throws Exception {
        Path missing = exportDir.resolve("gone.xlsx");
        Path present = exportDir.resolve("present.xlsx");
        Files.writeString(present, "x");
        when(exportTaskMapper.selectList(any())).thenReturn(List.of(task(3L, missing), task(4L, present)));

        int removed = service.cleanExpiredFiles();

        assertEquals(1, removed);
        assertFalse(Files.exists(present));
    }
}
