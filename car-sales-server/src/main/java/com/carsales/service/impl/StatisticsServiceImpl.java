package com.carsales.service.impl;

import com.carsales.common.enums.CustomerSource;
import com.carsales.common.enums.IntentLevel;
import com.carsales.common.enums.Satisfaction;
import com.carsales.dto.StatisticsQuery;
import com.carsales.mapper.StatisticsMapper;
import com.carsales.service.StatisticsService;
import com.carsales.vo.NameValueVO;
import com.carsales.vo.StatisticsCustomerVO;
import com.carsales.vo.StatisticsSalesVO;
import com.carsales.vo.StatisticsStockVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据统计服务实现（FR-10.1 ~ FR-10.8）。
 *
 * <p>统计直接基于业务表实时聚合（CLAUDE.md 3.6），不建冗余统计表；
 * 维度拆分中的编码（意向等级/客户来源/满意度）在 VO 层译码为中文名。</p>
 */
@Slf4j
@Service
public class StatisticsServiceImpl implements StatisticsService {

    /** 月份键格式（与 SQL DATE_FORMAT '%Y-%m' 对齐） */
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final StatisticsMapper statisticsMapper;

    public StatisticsServiceImpl(StatisticsMapper statisticsMapper) {
        this.statisticsMapper = statisticsMapper;
    }

    @Override
    public StatisticsSalesVO salesSummary(StatisticsQuery query) {
        StatisticsSalesVO vo = statisticsMapper.selectSalesSummary(query);
        if (vo == null) {
            vo = new StatisticsSalesVO();
        }
        // 折线图需要连续月份 x 轴，补齐无单月（value=0），否则数据稀疏时只有孤立点画不出折线
        vo.setMonthlyTrend(fillTrendMonths(query, statisticsMapper.selectMonthlyTrend(query)));
        vo.setByBrand(statisticsMapper.selectSalesByBrand(query));
        vo.setByModel(statisticsMapper.selectSalesByModel(query));
        vo.setByStaff(statisticsMapper.selectSalesByStaff(query));
        return vo;
    }

    /**
     * 月度趋势补齐连续月份（FR-10.2 折线图连续 x 轴）。
     *
     * <p>SQL 聚合只返回有订单的月份，数据稀疏时折线无法成形。此处逐月补齐空月（value=0，
     * 真实统计口径——当月确实无订单）：显式传 startDate/endDate 时按该范围逐月；
     * 否则默认近 12 个月（含当月），数据月份超出窗口时向外扩展，保证不丢真实数据月。</p>
     */
    private List<NameValueVO> fillTrendMonths(StatisticsQuery query, List<NameValueVO> raw) {
        Map<String, Long> countByMonth = new LinkedHashMap<>();
        if (raw != null) {
            for (NameValueVO row : raw) {
                countByMonth.merge(row.getName(), row.getValue() == null ? 0L : row.getValue(), Long::sum);
            }
        }

        LocalDate startMonth;
        LocalDate endMonth;
        LocalDate rangeStart = parseMonth(query == null ? null : query.getStartDate());
        LocalDate rangeEnd = parseMonth(query == null ? null : query.getEndDate());
        if (rangeStart != null && rangeEnd != null) {
            startMonth = rangeStart;
            endMonth = rangeEnd;
        } else {
            LocalDate current = LocalDate.now().withDayOfMonth(1);
            startMonth = current.minusMonths(11);
            endMonth = current;
            for (String month : countByMonth.keySet()) {
                LocalDate d = parseMonth(month);
                if (d == null) {
                    continue;
                }
                if (d.isBefore(startMonth)) {
                    startMonth = d;
                }
                if (d.isAfter(endMonth)) {
                    endMonth = d;
                }
            }
        }
        if (endMonth.isBefore(startMonth)) {
            LocalDate tmp = startMonth;
            startMonth = endMonth;
            endMonth = tmp;
        }

        List<NameValueVO> filled = new ArrayList<>();
        for (LocalDate m = startMonth; !m.isAfter(endMonth); m = m.plusMonths(1)) {
            String key = m.format(MONTH_FORMAT);
            filled.add(new NameValueVO(key, countByMonth.getOrDefault(key, 0L), null));
        }
        return filled;
    }

    /** 解析 yyyy-MM-dd / yyyy-MM 为当月 1 日；空值或格式非法返回 null */
    private LocalDate parseMonth(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        String month = text.length() >= 7 ? text.substring(0, 7) : text;
        try {
            return YearMonth.parse(month, MONTH_FORMAT).atDay(1);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @Override
    public StatisticsStockVO stockSummary() {
        StatisticsStockVO vo = statisticsMapper.selectStockSummary();
        if (vo == null) {
            vo = new StatisticsStockVO();
        }
        vo.setByModel(statisticsMapper.selectStockByModel());
        return vo;
    }

    @Override
    public StatisticsCustomerVO customerSummary(StatisticsQuery query) {
        StatisticsCustomerVO vo = statisticsMapper.selectCustomerSummary(query);
        if (vo == null) {
            vo = new StatisticsCustomerVO();
        }

        List<NameValueVO> byIntent = statisticsMapper.selectCustomerByIntent();
        byIntent.forEach(i -> {
            IntentLevel level = IntentLevel.ofNullable(i.getName());
            i.setName(level == null ? "未知" : level.getDesc());
        });
        vo.setByIntent(byIntent);

        List<NameValueVO> bySource = statisticsMapper.selectCustomerBySource();
        bySource.forEach(s -> {
            CustomerSource source = tryParseInt(s.getName()) == null
                    ? null : CustomerSource.ofNullable(tryParseInt(s.getName()));
            s.setName(source == null ? "未知" : source.getDesc());
        });
        vo.setBySource(bySource);

        vo.setByStaff(statisticsMapper.selectCustomerByStaff());

        // 回访统计：总次数 = 满意度分布之和
        List<NameValueVO> bySatisfaction = statisticsMapper.selectRevisitBySatisfaction(query);
        long revisitCount = 0;
        for (NameValueVO s : bySatisfaction) {
            Satisfaction satisfaction = tryParseInt(s.getName()) == null
                    ? null : Satisfaction.ofNullable(tryParseInt(s.getName()));
            s.setName(satisfaction == null ? "未评价" : satisfaction.getDesc());
            revisitCount += (s.getValue() == null ? 0 : s.getValue());
        }
        vo.setBySatisfaction(bySatisfaction);
        vo.setRevisitCount(revisitCount);

        // 成交转化率 = 成交客户 / 总客户 * 100%
        long total = vo.getTotalCount() == null ? 0 : vo.getTotalCount();
        long dealt = vo.getDealtCount() == null ? 0 : vo.getDealtCount();
        vo.setConversionRate(total == 0 ? "0.00"
                : String.format("%.2f", dealt * 100.0 / total));

        return vo;
    }

    /** 安全解析整数（统计编码名），失败返回 null */
    private Integer tryParseInt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
