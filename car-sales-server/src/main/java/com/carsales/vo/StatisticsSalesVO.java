package com.carsales.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 车辆销售统计 VO（FR-10.1 ~ FR-10.4）。
 */
@Getter
@Setter
public class StatisticsSalesVO {

    /** 订单总数 */
    private Long orderCount;

    /** 已交车数（delivered=1） */
    private Long deliveryCount;

    /** 成交总额（已完成订单 deal_price 之和，元） */
    private String dealAmount;

    /** 定金总额（元） */
    private String depositAmount;

    /** 月度销量趋势（折线图：name=月份，value=订单数） */
    private List<NameValueVO> monthlyTrend;

    /** 按品牌销量（柱状图：name=品牌，value=销量，amount=销售额） */
    private List<NameValueVO> byBrand;

    /** 按车型销量（饼图：name=车型，value=销量） */
    private List<NameValueVO> byModel;

    /** 按销售顾问（name=销售姓名，value=销量，amount=销售额） */
    private List<NameValueVO> byStaff;
}
