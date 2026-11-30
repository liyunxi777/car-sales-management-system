package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.StatusPatchForm;
import com.carsales.dto.VehicleModelForm;
import com.carsales.dto.VehicleModelQuery;
import com.carsales.vo.ModelOptionVO;
import com.carsales.vo.VehicleModelVO;

import java.util.List;

/**
 * 车型服务（需求 5.9，FR-9.5 / FR-9.6 / FR-9.7）。
 *
 * <p>契约见 {@code docs/api/04-品牌车型分类-接口契约.md} §五。</p>
 *
 * <p>查询类方法对全部登录角色开放（车辆录入、客户意向车型都需要车型下拉）；
 * 写操作仅 ADMIN。</p>
 */
public interface VehicleModelService {

    /**
     * 分页查询车型（含品牌名、实际生效的预警阈值、车辆引用标记）。
     *
     * @param query 查询条件与分页参数
     * @return 分页结果，records 永不为 null
     */
    PageResult<VehicleModelVO> pageQuery(VehicleModelQuery query);

    /**
     * 车型详情。
     *
     * @throws com.carsales.common.exception.BizException 3002 车型不存在
     */
    VehicleModelVO getDetail(Long id);

    /**
     * 启用车型下拉选项（不分页、不截断）。
     *
     * @param brandId 按品牌过滤，null 表示不限
     */
    List<ModelOptionVO> listOptions(Long brandId);

    /**
     * 新增车型（服务端固定 status=1 启用）。
     *
     * @throws com.carsales.common.exception.BizException
     *         3002 品牌不存在、3009 车型名重复、3016 指导价区间倒挂、3017 预警阈值倒挂
     */
    VehicleModelVO create(VehicleModelForm form);

    /**
     * 修改车型资料。不含状态（走 {@link #patchStatus}）。
     *
     * <p>{@code brandId}：未被车辆引用时可改；已被引用且传入值与原值不同时报 3015。</p>
     *
     * @throws com.carsales.common.exception.BizException 3002、3009、3015、3016、3017
     */
    VehicleModelVO updateProfile(Long id, VehicleModelForm form);

    /**
     * 启用/停用车型。**不级联**影响所属品牌（契约 §四.6）。
     *
     * @throws com.carsales.common.exception.BizException 3002 车型不存在
     */
    VehicleModelVO patchStatus(Long id, StatusPatchForm form);

    /**
     * 逻辑删除车型。前置条件：未被任何车辆档案引用（FR-9.6）。
     *
     * @throws com.carsales.common.exception.BizException 3002 车型不存在、3013 已被车辆引用
     */
    void delete(Long id);
}
