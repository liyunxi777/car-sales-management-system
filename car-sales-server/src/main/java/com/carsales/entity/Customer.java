package com.carsales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.carsales.common.entity.BaseEntity;
import com.carsales.common.enums.CustomerSource;
import com.carsales.common.enums.CustomerStatus;
import com.carsales.common.enums.Gender;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 客户，对应表 t_customer（FR-3.1）。
 *
 * <p>唯一约束 {@code uk_customer_sales_phone (sales_id, phone, deleted)}：
 * 同一销售顾问名下手机号唯一，跨顾问允许重复（FR-3.8）。</p>
 *
 * <p>{@code intentLevel} 为 CHAR(1) 字符串编码，实体直接用 String 存储，
 * 不映射 IntentLevel 枚举（该枚举无 {@code @EnumValue}，避免 MP 自动映射失败）；
 * 译码在 VO 转换层用 {@code IntentLevel.ofNullable} 完成。</p>
 */
@Getter
@Setter
@TableName("t_customer")
public class Customer extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 客户姓名 */
    private String name;

    /** 性别：0 未知 / 1 男 / 2 女 */
    private Gender gender;

    /** 联系电话 */
    private String phone;

    /** 意向品牌 ID */
    private Long intentBrandId;

    /** 意向车型 ID */
    private Long intentModelId;

    /** 意向等级：H / A / B / C（CHAR(1)） */
    private String intentLevel;

    /** 客户来源 */
    private CustomerSource source;

    /** 客户状态：1 跟进中 / 2 已成交 / 3 已流失 */
    private CustomerStatus status;

    /** 归属销售顾问 ID（t_employee.id） */
    private Long salesId;

    /** 下次跟进时间（今日待跟进依据） */
    private LocalDateTime nextFollowTime;

    /** 成交时间（订单收款确认时写入） */
    private LocalDateTime dealTime;

    /** 备注 */
    private String remark;
}
