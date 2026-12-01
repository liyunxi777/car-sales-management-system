package com.carsales.mapper;

import com.carsales.dto.StatisticsQuery;
import com.carsales.vo.NameValueVO;
import com.carsales.vo.StatisticsCustomerVO;
import com.carsales.vo.StatisticsSalesVO;
import com.carsales.vo.StatisticsStockVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 统计聚合 Mapper（无对应实体，纯聚合查询，见 XML）。
 *
 * <p>统计直接基于业务表聚合（CLAUDE.md 3.6），不建冗余统计表。</p>
 */
@Mapper
public interface StatisticsMapper {

    /** 销售汇总：订单数、已交车数、成交额、定金 */
    StatisticsSalesVO selectSalesSummary(@Param("q") StatisticsQuery query);

    /** 月度销量趋势（按订单创建月份） */
    List<NameValueVO> selectMonthlyTrend(@Param("q") StatisticsQuery query);

    /** 按品牌销量/销售额 */
    List<NameValueVO> selectSalesByBrand(@Param("q") StatisticsQuery query);

    /** 按车型销量 */
    List<NameValueVO> selectSalesByModel(@Param("q") StatisticsQuery query);

    /** 按销售顾问销量/销售额 */
    List<NameValueVO> selectSalesByStaff(@Param("q") StatisticsQuery query);

    /** 库存汇总：在库总数、库存总值、预警数 */
    StatisticsStockVO selectStockSummary();

    /** 各车型在库数/库存值 */
    List<NameValueVO> selectStockByModel();

    /** 客户汇总：总量、新增、成交数 */
    StatisticsCustomerVO selectCustomerSummary(@Param("q") StatisticsQuery query);

    /** 客户意向等级分布 */
    List<NameValueVO> selectCustomerByIntent();

    /** 客户来源分布 */
    List<NameValueVO> selectCustomerBySource();

    /** 按销售顾问客户数/成交量 */
    List<NameValueVO> selectCustomerByStaff();

    /** 回访次数 + 满意度分布 */
    List<NameValueVO> selectRevisitBySatisfaction(@Param("q") StatisticsQuery query);
}
