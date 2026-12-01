package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.VehicleForm;
import com.carsales.dto.VehicleQuery;
import com.carsales.vo.StockSummaryVO;
import com.carsales.vo.VehicleVO;

import java.util.List;

/**
 * 车辆档案服务（FR-2.x / FR-4.x）。契约见 docs/api/05-车辆档案与库存-接口契约.md。
 */
public interface VehicleService {

    /** 分页查询车辆 */
    PageResult<VehicleVO> pageQuery(VehicleQuery query);

    /** 车辆详情 */
    VehicleVO getDetail(Long id);

    /** 新增入库（状态置「在库」，写入库日志） */
    VehicleVO create(VehicleForm form);

    /** 编辑（VIN 不可改） */
    VehicleVO update(Long id, VehicleForm form);

    /** 删除（仅 ADMIN；已售不可删） */
    void delete(Long id);

    /** 各车型在库数量汇总 */
    List<StockSummaryVO> stockSummary();

    /**
     * 原子占用车辆（在库 → 已预定），供订单提交使用（CLAUDE.md 3.2）。
     *
     * @return 是否占用成功；false 表示车辆已不在库
     */
    boolean occupyVehicle(Long id);

    /** 原子释放车辆（已预定 → 在库），供订单撤回/驳回/取消使用 */
    void releaseVehicle(Long id);

    /** 原子售出车辆（已预定 → 已售），供订单收款确认使用；失败抛业务异常 */
    void markVehicleSold(Long id);
}
