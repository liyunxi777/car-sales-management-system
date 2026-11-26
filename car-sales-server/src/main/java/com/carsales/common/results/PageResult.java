package com.carsales.common.results;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 统一分页返回体：{@code { total, records, pageNum, pageSize }}。
 *
 * <p>与 {@link Result} 组合使用：{@code Result<PageResult<XxxVO>>}。</p>
 *
 * @param <T> 记录类型
 */
@Getter
@Setter
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private long total;

    /** 当前页数据 */
    private List<T> records;

    /** 当前页码，从 1 开始 */
    private long pageNum;

    /** 每页条数 */
    private long pageSize;

    public PageResult() {
        this.records = new ArrayList<>();
    }

    public PageResult(long total, List<T> records, long pageNum, long pageSize) {
        this.total = total;
        this.records = records == null ? new ArrayList<>() : records;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    /**
     * 由 MyBatis-Plus 分页对象构建空壳（records 由 Service 转换为 VO 后填充）。
     */
    public static <T> PageResult<T> of(IPage<?> page) {
        return new PageResult<>(page.getTotal(), new ArrayList<>(), page.getCurrent(), page.getSize());
    }

    public static <T> PageResult<T> of(long total, List<T> records, long pageNum, long pageSize) {
        return new PageResult<>(total, records, pageNum, pageSize);
    }

    public static <T> PageResult<T> empty(long pageNum, long pageSize) {
        return new PageResult<>(0L, new ArrayList<>(), pageNum, pageSize);
    }
}