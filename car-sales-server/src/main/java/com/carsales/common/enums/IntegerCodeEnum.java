package com.carsales.common.enums;

/**
 * TINYINT 编码枚举的标记接口，约定 {@code getCode() / getDesc()} 两个访问器。
 *
 * <p>之所以只做标记、不直接继承 {@code IEnum<Integer>}：MyBatis-Plus 的 IEnum 配合
 * 枚举常量体（带各自 {@code toString}）编译会报
 * {@code 类型参数 C 不在类型变量 T 的范围内}，故改由各枚举自带 {@code of/ofNullable}、
 * 统一委托给 {@link AbstractCodeEnum}。</p>
 */
public interface IntegerCodeEnum {

    /** 数据库存值 */
    Integer getCode();

    /** 中文名称，与 sql/dict.sql 的 name 一致 */
    String getDesc();
}