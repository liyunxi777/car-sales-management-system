package com.carsales.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 车辆引用统计 Mapper（只读，服务于 {@code VehicleReferenceService}）。
 *
 * <p><b>刻意不继承 {@code BaseMapper<Vehicle>}</b>：车辆管理模块尚未设计，
 * 提前创建 {@code Vehicle} 实体会把未定的字段口径固化下来，等真正开发时反而要改。
 * 这里只做 COUNT 统计，不需要实体映射。</p>
 *
 * <p>SQL 写在 {@code resources/mapper/VehicleRefMapper.xml}（CLAUDE.md 2.5：
 * 复杂查询写 XML、禁止 {@code SELECT *}、参数一律 {@code #{}}）。</p>
 */
@Mapper
public interface VehicleRefMapper {

    /**
     * 统计引用指定车型的未删除车辆数。
     *
     * @param modelId 车型 ID
     * @return 车辆数
     */
    long countByModelId(@Param("modelId") Long modelId);

    /**
     * 批量统计多个车型的被引用数。
     *
     * @param modelIds 车型 ID 集合，调用方保证非空
     * @return 每行 {@code {modelId, cnt}}，仅含 cnt > 0 的车型
     */
    List<Map<String, Object>> countByModelIds(@Param("modelIds") Collection<Long> modelIds);

    /**
     * 统计某品牌下的未删除车辆总数（经车型关联）。
     *
     * @param brandId 品牌 ID
     * @return 车辆数
     */
    long countByBrandId(@Param("brandId") Long brandId);
}
