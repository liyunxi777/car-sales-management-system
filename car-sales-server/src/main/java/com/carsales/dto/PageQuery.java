package com.carsales.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.io.Serializable;

/**
 * 分页查询入参基类，所有 {@code XxxQuery} 继承本类。
 *
 * <p>页码从 1 开始；{@code pageSize} 上限 200 与 {@code MybatisPlusConfig} 的
 * {@code PaginationInnerInterceptor.setMaxLimit} 保持一致——前端传超大值不会拖垮数据库，
 * 且两侧口径一致，避免出现「前端以为查了 1000 条、实际只回 200 条」的隐性截断。</p>
 *
 * <p>字段名 {@code pageNum}/{@code pageSize} 与 {@code PageResult} 一致（CLAUDE.md 2.3），
 * 前端可直接把分页组件的 v-model 透传给查询接口。</p>
 */
@Getter
@Setter
public abstract class PageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 单页最大条数，与 MybatisPlusConfig.MAX_PAGE_SIZE 一致 */
    public static final int MAX_PAGE_SIZE = 200;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数 */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = MAX_PAGE_SIZE, message = "每页条数不能超过 " + MAX_PAGE_SIZE)
    private Long pageSize = 10L;
}
