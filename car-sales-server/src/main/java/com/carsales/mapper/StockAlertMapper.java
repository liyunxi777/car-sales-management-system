package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.dto.StockAlertQuery;
import com.carsales.entity.StockAlert;
import com.carsales.vo.StockAlertVO;
import org.apache.ibatis.annotations.Param;

/**
 * 库存预警 Mapper（FR-4.3 / FR-4.4）。
 */
public interface StockAlertMapper extends BaseMapper<StockAlert> {

    /**
     * 分页查询预警，LEFT JOIN 车型/品牌/员工带出名称。
     */
    IPage<StockAlertVO> selectAlertPage(Page<?> page, @Param("q") StockAlertQuery q);

    /** 预警详情（带品牌/车型/处理人名称） */
    StockAlertVO selectAlertDetail(@Param("id") Long id);

    /**
     * upsert 预警（CLAUDE.md 2.5）：按 (model_id, alert_type) 唯一键，
     * 存在则更新 current_stock / threshold_value / alert_time 并重置为未处理。
     *
     * @return 影响行数
     */
    int upsertAlert(@Param("modelId") Long modelId,
                    @Param("alertType") Integer alertType,
                    @Param("currentStock") Integer currentStock,
                    @Param("thresholdValue") Integer thresholdValue,
                    @Param("alertTime") java.time.LocalDateTime alertTime,
                    @Param("remark") String remark);
}
