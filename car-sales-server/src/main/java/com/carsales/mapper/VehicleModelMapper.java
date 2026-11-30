package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.carsales.dto.VehicleModelQuery;
import com.carsales.entity.VehicleModel;
import com.carsales.vo.ModelOptionVO;
import com.carsales.vo.VehicleModelVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 车型 Mapper。
 *
 * <p>分页与下拉查询走 XML（{@code resources/mapper/VehicleModelMapper.xml}），
 * 因为要 LEFT JOIN t_vehicle_model 的品牌名、且禁止 {@code SELECT *}（CLAUDE.md 2.5）；
 * 简单 CRUD 用 MyBatis-Plus 内置方法。</p>
 */
@Mapper
public interface VehicleModelMapper extends BaseMapper<VehicleModel> {

    /**
     * 车型分页查询，直接映射为 VO（含 brandName）。
     *
     * @param page  分页参数，由 MyBatis-Plus 分页插件处理
     * @param query 查询条件
     * @return 分页结果，records 为 VO
     */
    IPage<VehicleModelVO> selectModelPage(IPage<VehicleModelVO> page,
                                          @Param("q") VehicleModelQuery query);

    /**
     * 车型详情（含 brandName）。
     *
     * @param id 车型 ID
     * @return VO，不存在返回 null
     */
    VehicleModelVO selectModelDetail(@Param("id") Long id);

    /**
     * 启用车型下拉选项，可按品牌过滤。
     *
     * @param brandId 品牌 ID，null 表示不限品牌
     * @return 选项列表，无数据返回空集合
     */
    List<ModelOptionVO> selectEnabledOptions(@Param("brandId") Long brandId);
}
