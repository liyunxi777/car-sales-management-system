package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.EnableStatus;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.BrandForm;
import com.carsales.dto.BrandQuery;
import com.carsales.dto.StatusPatchForm;
import com.carsales.entity.Brand;
import com.carsales.entity.VehicleModel;
import com.carsales.mapper.BrandMapper;
import com.carsales.mapper.VehicleModelMapper;
import com.carsales.service.BrandService;
import com.carsales.vo.BrandOptionVO;
import com.carsales.vo.BrandVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 品牌服务实现（FR-9.4 / FR-9.6）。契约见 docs/api/04-品牌车型分类-接口契约.md §四。
 *
 * <p>状态相互独立：停用品牌不级联停用其下车型（本轮确认的决策，理由见契约 §四.6）。</p>
 */
@Slf4j
@Service
public class BrandServiceImpl extends ServiceImpl<BrandMapper, Brand> implements BrandService {

    private final VehicleModelMapper vehicleModelMapper;

    public BrandServiceImpl(VehicleModelMapper vehicleModelMapper) {
        this.vehicleModelMapper = vehicleModelMapper;
    }

    @Override
    public PageResult<BrandVO> pageQuery(BrandQuery query) {
        LambdaQueryWrapper<Brand> wrapper = new LambdaQueryWrapper<Brand>()
                .like(StringUtils.hasText(query.getKeyword()), Brand::getBrandName, query.getKeyword())
                .eq(query.getStatus() != null, Brand::getStatus,
                        query.getStatus() == null ? null : EnableStatus.ofNullable(query.getStatus()))
                // sortNo 是品牌的主要排序手段，同序号时按 id 保证翻页顺序稳定
                .orderByAsc(Brand::getSortNo)
                .orderByAsc(Brand::getId);

        Page<Brand> page = this.page(Page.of(query.getPageNum(), query.getPageSize()), wrapper);
        List<Brand> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.empty(page.getCurrent(), page.getSize());
        }

        // 批量统计车型数，避免逐行查询造成 N+1
        Map<Long, Long> modelCounts = fetchModelCounts(
                records.stream().map(Brand::getId).collect(Collectors.toList()));

        List<BrandVO> vos = records.stream()
                .map(brand -> toVO(brand, modelCounts.getOrDefault(brand.getId(), 0L)))
                .collect(Collectors.toList());
        return PageResult.of(page.getTotal(), vos, page.getCurrent(), page.getSize());
    }

    @Override
    public BrandVO getDetail(Long id) {
        Brand brand = requireBrand(id);
        return toVO(brand, countModels(id));
    }

    @Override
    public List<BrandOptionVO> listOptions() {
        List<Brand> brands = this.list(new LambdaQueryWrapper<Brand>()
                .eq(Brand::getStatus, EnableStatus.ENABLED)
                .orderByAsc(Brand::getSortNo)
                .orderByAsc(Brand::getId));
        // 下拉选项不分页、不截断：被静默截断会让用户选不到自己的品牌（契约 §四.3）
        return brands.stream().map(brand -> {
            BrandOptionVO vo = new BrandOptionVO();
            vo.setId(brand.getId());
            vo.setBrandName(brand.getBrandName());
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BrandVO create(BrandForm form) {
        String brandName = form.getBrandName().trim();
        // 显式查重而非依赖唯一索引：撞索引会抛 SQLException 被转成 500「系统繁忙」，
        // 用户看不到「品牌名称已存在」这样的可读提示
        ensureNameAvailable(brandName, null);

        Brand brand = new Brand();
        brand.setBrandName(brandName);
        brand.setLogoPath(form.getLogoPath());
        // 状态由服务端固定为启用，不接受前端传值，避免构造出「新建即停用」的脏数据
        brand.setStatus(EnableStatus.ENABLED);
        brand.setSortNo(form.getSortNo() == null ? 0 : form.getSortNo());
        brand.setRemark(form.getRemark());
        this.save(brand);

        log.info("新增品牌：brandId={}, brandName={}, 操作人={}",
                brand.getId(), brandName, UserContext.getUserId());
        return toVO(brand, 0L);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BrandVO updateProfile(Long id, BrandForm form) {
        Brand brand = requireBrand(id);
        String brandName = form.getBrandName().trim();
        // 改名时排除自身，否则改自己的其他字段也会撞「名称已存在」
        ensureNameAvailable(brandName, id);

        brand.setBrandName(brandName);
        brand.setLogoPath(form.getLogoPath());
        brand.setSortNo(form.getSortNo() == null ? 0 : form.getSortNo());
        brand.setRemark(form.getRemark());
        // 不改 status：停用是独立业务动作，走 patchStatus
        this.updateById(brand);

        log.info("修改品牌：brandId={}, brandName={}, 操作人={}", id, brandName, UserContext.getUserId());
        return toVO(requireBrand(id), countModels(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BrandVO patchStatus(Long id, StatusPatchForm form) {
        Brand brand = requireBrand(id);
        EnableStatus target = EnableStatus.ofNullable(form.getStatus());
        if (target == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "状态只能为 0（停用）或 1（启用）");
        }

        brand.setStatus(target);
        this.updateById(brand);

        // 不级联其下车型：级联停用后「重新启用品牌」时无法区分哪些车型原本就是停用的，
        // 会造成状态失真（契约 §四.6）
        log.info("品牌{}：brandId={}, 操作人={}", target == EnableStatus.ENABLED ? "启用" : "停用",
                id, UserContext.getUserId());
        return toVO(brand, countModels(id));
    }

    /**
     * 逻辑删除品牌。
     *
     * <p>前置条件：品牌下不存在任何未删除车型（含已停用的）。逐层删除保证层级一致，
     * 避免级联删除波及多行难以撤销，也避免产生查不到父品牌的孤儿车型（契约 §四.7）。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Brand brand = requireBrand(id);
        long models = countModels(id);
        if (models > 0) {
            log.warn("拒绝删除品牌：brandId={}, 其下仍有 {} 个车型", id, models);
            throw new BizException(ResultCode.BRAND_IN_USE,
                    String.format("该品牌下仍有 %d 个车型，请先删除车型后再删除品牌", models));
        }

        this.removeById(id);
        log.info("删除品牌（逻辑删除）：brandId={}, brandName={}, 操作人={}",
                id, brand.getBrandName(), UserContext.getUserId());
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    /** 取品牌，不存在抛 3002 */
    private Brand requireBrand(Long id) {
        Brand brand = this.getById(id);
        if (brand == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "品牌不存在或已被删除");
        }
        return brand;
    }

    /** 统计某品牌下未删除车型数（含已停用的） */
    private long countModels(Long brandId) {
        Long count = vehicleModelMapper.selectCount(new LambdaQueryWrapper<VehicleModel>()
                .eq(VehicleModel::getBrandId, brandId));
        return count == null ? 0L : count;
    }

    /** 批量统计车型数，返回 {brandId: count} */
    private Map<Long, Long> fetchModelCounts(List<Long> brandIds) {
        List<Map<String, Object>> rows = baseMapper.countModelsByBrandIds(brandIds);
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(
                row -> toLong(row.get("brandId")),
                row -> toLong(row.get("cnt")),
                (a, b) -> a));
    }

    /** 品牌名唯一性校验；excludeId 非空时排除自身（改名场景） */
    private void ensureNameAvailable(String brandName, Long excludeId) {
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<Brand>()
                .eq(Brand::getBrandName, brandName)
                .ne(excludeId != null, Brand::getId, excludeId));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.BRAND_NAME_DUPLICATED);
        }
    }

    /** Entity → VO（Entity 不出 Service，CLAUDE.md 2.1） */
    private BrandVO toVO(Brand brand, long modelCount) {
        BrandVO vo = new BrandVO();
        vo.setId(brand.getId());
        vo.setBrandName(brand.getBrandName());
        vo.setLogoPath(brand.getLogoPath());
        EnableStatus status = brand.getStatus();
        vo.setStatus(status == null ? null : status.getCode());
        vo.setStatusName(status == null ? null : status.getDesc());
        vo.setSortNo(brand.getSortNo());
        vo.setRemark(brand.getRemark());
        vo.setModelCount((int) modelCount);
        vo.setCreateTime(brand.getCreateTime());
        return vo;
    }

    /** JDBC 数值列可能是 Integer/Long/BigInteger，统一经 Number 转换避免 ClassCastException */
    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null ? 0L : Long.valueOf(value.toString());
    }
}
