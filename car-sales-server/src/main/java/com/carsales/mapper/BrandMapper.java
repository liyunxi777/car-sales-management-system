package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carsales.entity.Brand;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 品牌 Mapper。简单 CRUD 用 MyBatis-Plus 内置方法（CLAUDE.md 1.2）；
 * 统计类查询写 XML：{@code resources/mapper/BrandMapper.xml}（CLAUDE.md 2.5）。
 */
@Mapper
public interface BrandMapper extends BaseMapper<Brand> {

    /**
     * 批量统计多个品牌下的未删除车型数，供列表页一次性填充 {@code modelCount}。
     *
     * <p>批量方法用于避免 N+1 查询：品牌列表 20 行若逐个统计就是 20 次往返。</p>
     *
     * @param brandIds 品牌 ID 集合，调用方保证非空
     * @return 每行 {@code {brandId, cnt}}，仅含 cnt > 0 的品牌；不返回 null
     */
    List<Map<String, Object>> countModelsByBrandIds(@Param("brandIds") Collection<Long> brandIds);
}
