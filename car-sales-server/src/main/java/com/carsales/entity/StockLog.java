package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.StockChangeReason;
import com.carsales.common.enums.VehicleStatus;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存变动日志，对应表 t_stock_log（FR-4.5）。
 *
 * <p>随车辆状态变更同事务写入，便于追溯「谁、何时、由什么状态变为什么状态」。
 * 新增入库时 before_status 为 null。</p>
 */
@Getter
@Setter
@TableName("t_stock_log")
public class StockLog extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 车辆 ID */
    private Long vehicleId;

    /** 变动前库存状态，NULL 表示新增入库 */
    private VehicleStatus beforeStatus;

    /** 变动后库存状态 */
    private VehicleStatus afterStatus;

    /** 变动原因 */
    private StockChangeReason reason;

    /** 关联订单 ID（原因非订单类时为空） */
    private Long orderId;

    /** 备注 */
    private String remark;
}
