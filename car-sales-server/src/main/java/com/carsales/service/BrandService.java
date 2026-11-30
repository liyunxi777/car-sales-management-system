package com.carsales.service;

import com.carsales.common.results.PageResult;
import com.carsales.dto.BrandForm;
import com.carsales.dto.BrandQuery;
import com.carsales.dto.StatusPatchForm;
import com.carsales.vo.BrandOptionVO;
import com.carsales.vo.BrandVO;

import java.util.List;

/**
 * 品牌服务（需求 5.9，FR-9.4 / FR-9.6）。
 *
 * <p>契约见 {@code docs/api/04-品牌车型分类-接口契约.md} §四。</p>
 *
 * <p>查询类方法对全部登录角色开放（FR-2.7：车辆的品牌必须从分类中选择，
 * 故各角色都需要读取下拉选项）；写操作仅 ADMIN，由 Controller 层 {@code @RequireRole} 拦截。</p>
 */
public interface BrandService {

    /** 分页查询品牌，按 sortNo 升序、id 升序 */
    PageResult<BrandVO> pageQuery(BrandQuery query);

    /**
     * 品牌详情。
     *
     * @throws com.carsales.common.exception.BizException 3002 品牌不存在
     */
    BrandVO getDetail(Long id);

    /** 启用品牌的下拉选项（不分页、不截断） */
    List<BrandOptionVO> listOptions();

    /**
     * 新增品牌（服务端固定 status=1 启用）。
     *
     * @throws com.carsales.common.exception.BizException 3008 品牌名称已存在
     */
    BrandVO create(BrandForm form);

    /**
     * 修改品牌资料（名称/排序/备注/Logo）。不含状态。
     *
     * @throws com.carsales.common.exception.BizException 3002 品牌不存在、3008 名称重复
     */
    BrandVO updateProfile(Long id, BrandForm form);

    /**
     * 启用/停用品牌。**不级联**影响其下车型（契约 §四.6）。
     *
     * @throws com.carsales.common.exception.BizException 3002 品牌不存在
     */
    BrandVO patchStatus(Long id, StatusPatchForm form);

    /**
     * 逻辑删除品牌。前置条件：品牌下不存在任何未删除车型。
     *
     * @throws com.carsales.common.exception.BizException 3002 品牌不存在、3012 已被车型引用
     */
    void delete(Long id);
}
