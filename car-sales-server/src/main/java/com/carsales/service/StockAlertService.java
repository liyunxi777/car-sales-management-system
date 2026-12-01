package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.StockAlertHandleForm;
import com.carsales.dto.StockAlertQuery;
import com.carsales.vo.StockAlertVO;

/**
 * 库存预警服务（FR-4.3 / FR-4.4）。契约见 docs/api/05-车辆档案与库存-接口契约.md。
 */
public interface StockAlertService {

    /** 分页查询预警 */
    PageResult<StockAlertVO> pageQuery(StockAlertQuery query);

    /** 标记已处理 */
    StockAlertVO handle(Long id, StockAlertHandleForm form);

    /**
     * 库存变动后刷新某车型的预警（FR-4.3）：对比阈值 upsert。
     * 在库数低于下限 → BELOW_MIN；高于上限 → ABOVE_MAX；正常区间不落预警。
     *
     * <p>在库数量由调用方（车辆模块）统计后传入，本方法不反向依赖车辆 Mapper，
     * 避免库存预警与车辆模块之间形成循环依赖（CLAUDE.md 2.1）。</p>
     *
     * @param modelId      车型 ID
     * @param inStockCount 当前在库数量（status = 1）
     */
    void refreshAlert(Long modelId, int inStockCount);
}
