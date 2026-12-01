package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.FuelType;
import com.carsales.common.enums.GearboxType;
import com.carsales.common.enums.VehicleStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 车辆档案，对应表 t_vehicle（FR-2.1）。
 *
 * <p>唯一约束 {@code uk_vehicle_vin (vin_code, deleted)}：VIN 全局唯一（CLAUDE.md 2.5）。
 * {@code version} 为乐观锁字段，防一车多卖由订单模块用
 * {@code UPDATE ... WHERE status=在库} 的原子占用实现（CLAUDE.md 3.2），本模块 CRUD 不依赖它。</p>
 *
 * <p>不建物理外键到 t_vehicle_model（CLAUDE.md 2.5），关联在 Service 层校验。</p>
 */
@Getter
@Setter
@TableName("t_vehicle")
public class Vehicle extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 车型 ID */
    private Long modelId;

    /** 车架号 VIN（17 位，全局唯一） */
    private String vinCode;

    /** 车身颜色 */
    private String color;

    /** 燃油类型 */
    private FuelType fuelType;

    /** 变速箱类型 */
    private GearboxType gearboxType;

    /** 指导价（元） */
    private BigDecimal guidePrice;

    /** 档案销售价（元），仅参考，成交价以订单为准 */
    private BigDecimal salePrice;

    /** 发动机号（P1） */
    private String engineNo;

    /** 生产日期（P1） */
    private LocalDate produceDate;

    /** 入库日期 */
    private LocalDate inboundDate;

    /** 库存状态：1 在库、2 已预定、3 已售、4 停售 */
    private VehicleStatus status;

    /** 乐观锁版本号 */
    private Integer version;

    /** 备注 */
    private String remark;
}
