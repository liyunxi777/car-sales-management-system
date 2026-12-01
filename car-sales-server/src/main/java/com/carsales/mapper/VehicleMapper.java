package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.VehicleQuery;
import com.carsales.entity.Vehicle;
import com.carsales.vo.StockSummaryVO;
import com.carsales.vo.VehicleVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 车辆档案 Mapper（FR-2.x / FR-4.x）。复杂查询（分页带品牌车型名、库存汇总）走 XML。
 */
public interface VehicleMapper extends BaseMapper<Vehicle> {

    /**
     * 分页查询车辆，LEFT JOIN 车型与品牌带出名称。
     *
     * @param page 分页参数
     * @param q    查询条件
     * @return 车辆 VO 分页
     */
    IPage<VehicleVO> selectVehiclePage(Page<?> page, @Param("q") VehicleQuery q);

    /** 车辆详情（带品牌名/车型名） */
    VehicleVO selectVehicleDetail(@Param("id") Long id);

    /** 各车型在库数量汇总（status = 1） */
    List<StockSummaryVO> selectStockSummary();

    /**
     * 原子占用车辆（在库 → 已预定），供订单提交/重新提交使用（CLAUDE.md 3.2 防一车多卖）。
     *
     * <p>用 {@code UPDATE ... WHERE status=在库} 的影响行数做并发控制，禁止先查后改两段式。</p>
     *
     * @return 影响行数，0 表示车辆已不在库（被其他订单占用或已售）
     */
    @Update("UPDATE t_vehicle SET status = 2, version = version + 1 "
            + "WHERE id = #{id} AND status = 1 AND deleted = 0")
    int occupyVehicle(@Param("id") Long id);

    /**
     * 原子释放车辆（已预定 → 在库），供订单撤回/驳回/取消使用（CLAUDE.md 3.2）。
     *
     * @return 影响行数
     */
    @Update("UPDATE t_vehicle SET status = 1, version = version + 1 "
            + "WHERE id = #{id} AND status = 2 AND deleted = 0")
    int releaseVehicle(@Param("id") Long id);

    /**
     * 原子售出车辆（已预定 → 已售），供订单收款确认使用（CLAUDE.md 3.3）。
     *
     * @return 影响行数，0 表示车辆已不在已预定状态
     */
    @Update("UPDATE t_vehicle SET status = 3, version = version + 1 "
            + "WHERE id = #{id} AND status = 2 AND deleted = 0")
    int markVehicleSold(@Param("id") Long id);
}
