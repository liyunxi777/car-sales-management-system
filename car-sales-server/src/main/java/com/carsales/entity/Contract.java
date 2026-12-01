package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.ContractStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 购车合同，对应表 t_contract（FR-6.1 ~ FR-6.5）。
 *
 * <p>仅「已审核」「已完成」订单可登记；一条订单最多一份有效合同
 * （{@code uk_contract_order (order_id, deleted)}）。交车后合同锁定（CLAUDE.md 3.6）。</p>
 */
@Getter
@Setter
@TableName("t_contract")
public class Contract extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 合同编号，全局唯一 */
    private String contractNo;

    /** 订单 ID */
    private Long orderId;

    /** 客户 ID（冗余，便于查询） */
    private Long customerId;

    /** 车辆 ID（冗余，便于查询） */
    private Long vehicleId;

    /** 合同成交价（元），默认取订单成交价 */
    private BigDecimal dealPrice;

    /** 合同定金（元） */
    private BigDecimal depositAmount;

    /** 签约日期 */
    private LocalDate signDate;

    /** 约定交付日期（P1） */
    private LocalDate deliveryDate;

    /** 合同状态：1 待签、2 已签、3 已作废 */
    private ContractStatus status;

    /** 合同附件相对路径（P1） */
    private String filePath;

    /** 附件原始文件名 */
    private String fileName;

    /** 备注 */
    private String remark;
}
