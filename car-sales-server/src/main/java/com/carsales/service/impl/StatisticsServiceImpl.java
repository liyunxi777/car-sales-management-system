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

import java.util.List;

/**
 * 数据统计服务实现（FR-10.1 ~ FR-10.8）。
 *
 * <p>统计直接基于业务表实时聚合（CLAUDE.md 3.6），不建冗余统计表；
 * 维度拆分中的编码（意向等级/客户来源/满意度）在 VO 层译码为中文名。</p>
 */
@Slf4j
@Service
public class StatisticsServiceImpl implements StatisticsService {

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
        vo.setMonthlyTrend(statisticsMapper.selectMonthlyTrend(query));
        vo.setByBrand(statisticsMapper.selectSalesByBrand(query));
        vo.setByModel(statisticsMapper.selectSalesByModel(query));
        vo.setByStaff(statisticsMapper.selectSalesByStaff(query));
        return vo;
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
