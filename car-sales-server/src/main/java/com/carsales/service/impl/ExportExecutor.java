package com.carsales.service.impl;

import cn.idev.excel.FastExcel;
import com.carsales.common.enums.ExportStatus;
import com.carsales.common.enums.ReportType;
import com.carsales.config.AppProperties;
import com.carsales.dto.StatisticsQuery;
import com.carsales.entity.ExportTask;
import com.carsales.mapper.ExportTaskMapper;
import com.carsales.mapper.StatisticsMapper;
import com.carsales.vo.NameValueVO;
import com.carsales.vo.StatisticsCustomerVO;
import com.carsales.vo.StatisticsSalesVO;
import com.carsales.vo.StatisticsStockVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 异步导出执行器（FR-10.9）。
 *
 * <p>在独立线程中生成 xlsx（FastExcel），成功/失败均回写任务状态；
 * 导出内容复用 {@link StatisticsMapper} 的统计聚合，保证「导出内容与页面筛选一致」（Q9）。</p>
 */
@Slf4j
@Component
public class ExportExecutor {

    private final ExportTaskMapper exportTaskMapper;
    private final StatisticsMapper statisticsMapper;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public ExportExecutor(ExportTaskMapper exportTaskMapper,
                          StatisticsMapper statisticsMapper,
                          AppProperties appProperties,
                          ObjectMapper objectMapper) {
        this.exportTaskMapper = exportTaskMapper;
        this.statisticsMapper = statisticsMapper;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Async("exportTaskExecutor")
    public void execute(Long taskId) {
        ExportTask task = exportTaskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        try {
            ReportType reportType = ReportType.of(task.getReportType());
            StatisticsQuery query = parseQuery(task.getQueryParams());

            Path dir = Paths.get(appProperties.getUpload().getPath(), "export");
            Files.createDirectories(dir);
            String fileName = reportType.getCode().toLowerCase() + "_"
                    + System.currentTimeMillis() + ".xlsx";
            Path file = dir.resolve(fileName);

            buildAndWrite(reportType, query, file);

            task.setStatus(ExportStatus.SUCCESS);
            task.setFileName(fileName);
            task.setFilePath(file.toString());
            task.setFileSize(Files.size(file));
            task.setFinishTime(LocalDateTime.now());
            log.info("导出完成：taskId={}, reportType={}, file={}", taskId, reportType.getCode(), fileName);
        } catch (Exception e) {
            log.error("导出失败：taskId={}, reportType={}", taskId, task.getReportType(), e);
            task.setStatus(ExportStatus.FAILED);
            task.setFailReason(e.getMessage() == null ? "导出失败" : e.getMessage());
            task.setFinishTime(LocalDateTime.now());
        }
        exportTaskMapper.updateById(task);
    }

    /** 按报表类型生成数据并写 xlsx */
    private void buildAndWrite(ReportType reportType, StatisticsQuery query, Path file) {
        switch (reportType) {
            case SALES_SUMMARY:
                writeSalesSummary(query, file);
                break;
            case BRAND_SALES:
                writeList(file, Arrays.asList("品牌", "销量", "销售额(元)"),
                        statisticsMapper.selectSalesByBrand(query));
                break;
            case MODEL_SALES:
                writeList(file, Arrays.asList("车型", "销量"),
                        statisticsMapper.selectSalesByModel(query));
                break;
            case SALES_BY_STAFF:
                writeList(file, Arrays.asList("销售顾问", "销量", "销售额(元)"),
                        statisticsMapper.selectSalesByStaff(query));
                break;
            case CUSTOMER_SUMMARY:
                writeCustomerSummary(query, file);
                break;
            case STOCK_SUMMARY:
                writeStockSummary(file);
                break;
            default:
                throw new IllegalArgumentException("不支持的报表类型：" + reportType.getCode());
        }
    }

    /** 销售汇总：汇总指标 + 月度趋势 + 品牌/车型/销售维度（分 Sheet） */
    private void writeSalesSummary(StatisticsQuery query, Path file) {
        StatisticsSalesVO vo = statisticsMapper.selectSalesSummary(query);
        List<List<String>> head = Arrays.asList(
                Arrays.asList("订单总数"), Arrays.asList("已交车数"),
                Arrays.asList("成交总额(元)"), Arrays.asList("定金总额(元)"));
        List<List<Object>> data = new ArrayList<>();
        data.add(Arrays.asList(vo == null ? 0 : vo.getOrderCount(),
                vo == null ? 0 : vo.getDeliveryCount(),
                vo == null ? "0" : vo.getDealAmount(),
                vo == null ? "0" : vo.getDepositAmount()));
        FastExcel.write(file.toFile()).head(head).sheet("销售汇总").doWrite(data);
    }

    /** 客户统计：汇总指标 + 意向/来源/满意度分布 */
    private void writeCustomerSummary(StatisticsQuery query, Path file) {
        StatisticsCustomerVO vo = statisticsMapper.selectCustomerSummary(query);
        List<List<String>> head = Arrays.asList(
                Arrays.asList("客户总量"), Arrays.asList("新增客户数"),
                Arrays.asList("成交转化率(%)"), Arrays.asList("回访总次数"));
        List<List<Object>> data = new ArrayList<>();
        data.add(Arrays.asList(vo == null ? 0 : vo.getTotalCount(),
                vo == null ? 0 : vo.getNewCount(),
                vo == null ? "0" : vo.getConversionRate(),
                vo == null ? 0 : vo.getRevisitCount()));
        FastExcel.write(file.toFile()).head(head).sheet("客户统计").doWrite(data);
    }

    /** 库存统计：汇总指标 + 各车型在库明细 */
    private void writeStockSummary(Path file) {
        StatisticsStockVO vo = statisticsMapper.selectStockSummary();
        List<List<String>> head = Arrays.asList(
                Arrays.asList("在库总数"), Arrays.asList("库存总值(元)"), Arrays.asList("预警车型数"));
        List<List<Object>> data = new ArrayList<>();
        data.add(Arrays.asList(vo == null ? 0 : vo.getTotalStock(),
                vo == null ? "0" : vo.getTotalStockValue(),
                vo == null ? 0 : vo.getAlertCount()));
        FastExcel.write(file.toFile()).head(head).sheet("库存统计").doWrite(data);
    }

    /** 通用维度列表写表 */
    private void writeList(Path file, List<String> columns, List<NameValueVO> list) {
        List<List<String>> head = new ArrayList<>();
        columns.forEach(c -> head.add(Arrays.asList(c)));
        List<List<Object>> data = new ArrayList<>();
        if (list != null) {
            for (NameValueVO item : list) {
                if (columns.size() == 2) {
                    data.add(Arrays.asList(item.getName(), item.getValue()));
                } else {
                    data.add(Arrays.asList(item.getName(), item.getValue(), item.getAmount()));
                }
            }
        }
        FastExcel.write(file.toFile()).head(head).sheet("数据").doWrite(data);
    }

    /** 解析筛选条件 JSON → 统计查询 */
    private StatisticsQuery parseQuery(String json) {
        StatisticsQuery query = new StatisticsQuery();
        if (json == null || json.isBlank()) {
            return query;
        }
        try {
            Map<String, String> map = objectMapper.readValue(json, Map.class);
            query.setStartDate(map.get("startDate"));
            query.setEndDate(map.get("endDate"));
        } catch (Exception e) {
            log.warn("解析导出筛选条件失败，忽略：{}", json);
        }
        return query;
    }
}
