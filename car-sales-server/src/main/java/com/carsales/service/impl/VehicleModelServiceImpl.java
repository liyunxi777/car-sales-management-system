package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.EnableStatus;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.config.AppProperties;
import com.carsales.dto.StatusPatchForm;
import com.carsales.dto.VehicleModelForm;
import com.carsales.dto.VehicleModelQuery;
import com.carsales.entity.Brand;
import com.carsales.entity.VehicleModel;
import com.carsales.mapper.BrandMapper;
import com.carsales.mapper.VehicleModelMapper;
import com.carsales.service.VehicleModelService;
import com.carsales.service.VehicleReferenceService;
import com.carsales.vo.ModelOptionVO;
import com.carsales.vo.VehicleModelVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 车型服务实现（FR-9.5 / FR-9.6 / FR-9.7）。
 * 契约见 docs/api/04-品牌车型分类-接口契约.md §五。
 *
 * <p>跨模块说明：车辆引用数经 {@link VehicleReferenceService} 获取，
 * 不直接注入车辆模块的 Mapper（CLAUDE.md 2.1）。</p>
 */
@Slf4j
@Service
public class VehicleModelServiceImpl extends ServiceImpl<VehicleModelMapper, VehicleModel>
        implements VehicleModelService {

    private final BrandMapper brandMapper;
    private final VehicleReferenceService vehicleReferenceService;
    private final AppProperties appProperties;

    public VehicleModelServiceImpl(BrandMapper brandMapper,
                                   VehicleReferenceService vehicleReferenceService,
                                   AppProperties appProperties) {
        this.brandMapper = brandMapper;
        this.vehicleReferenceService = vehicleReferenceService;
        this.appProperties = appProperties;
    }

    @Override
    public PageResult<VehicleModelVO> pageQuery(VehicleModelQuery query) {
        IPage<VehicleModelVO> page = baseMapper.selectModelPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        List<VehicleModelVO> records = page.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.empty(page.getCurrent(), page.getSize());
        }

        // 批量取引用数后逐行填充，避免 N+1 查询
        Map<Long, Long> refCounts = vehicleReferenceService.countByModelIds(
                records.stream().map(VehicleModelVO::getId).collect(Collectors.toList()));
        records.forEach(vo -> {
            long count = refCounts.getOrDefault(vo.getId(), 0L);
            vo.setVehicleCount(count);
            vo.setReferenced(count > 0);
            applyDefaults(vo);
        });

        return PageResult.of(page.getTotal(), records, page.getCurrent(), page.getSize());
    }

    @Override
    public VehicleModelVO getDetail(Long id) {
        VehicleModelVO vo = baseMapper.selectModelDetail(id);
        if (vo == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "车型不存在或已被删除");
        }
        long count = vehicleReferenceService.countByModelId(id);
        vo.setVehicleCount(count);
        vo.setReferenced(count > 0);
        applyDefaults(vo);
        return vo;
    }

    @Override
    public List<ModelOptionVO> listOptions(Long brandId) {
        List<ModelOptionVO> options = baseMapper.selectEnabledOptions(brandId);
        // 下拉选项不分页、不截断（同品牌 options 的理由，见契约 §四.3）
        return options == null ? List.of() : options;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VehicleModelVO create(VehicleModelForm form) {
        Long brandId = form.getBrandId();
        requireBrand(brandId);
        String modelName = form.getModelName().trim();
        validateRanges(form.getPriceMin(), form.getPriceMax(),
                form.getStockAlertMin(), form.getStockAlertMax());
        // 显式查重而非依赖唯一索引 uk_model_brand_name：撞索引会被转成 500，
        // 用户看不到「该品牌下车型名称已存在」的可读提示
        ensureNameAvailable(brandId, modelName, null);

        VehicleModel model = new VehicleModel();
        model.setBrandId(brandId);
        model.setModelName(modelName);
        model.setPriceMin(form.getPriceMin());
        model.setPriceMax(form.getPriceMax());
        model.setStockAlertMin(form.getStockAlertMin());
        model.setStockAlertMax(form.getStockAlertMax());
        // 状态由服务端固定为启用，不接受前端传值
        model.setStatus(EnableStatus.ENABLED);
        model.setRemark(form.getRemark());
        this.save(model);

        log.info("新增车型：modelId={}, brandId={}, modelName={}, 操作人={}",
                model.getId(), brandId, modelName, UserContext.getUserId());
        return getDetail(model.getId());
    }

    /**
     * 修改车型资料。
     *
     * <p>{@code brandId} 的条件可改逻辑（契约 §五.12）：未被车辆引用时允许改品牌（便于纠正录入错误）；
     * 已被引用时锁定——已入库车辆通过 model_id 关联车型，改品牌会让这些车辆的品牌归属事后漂移，
     * 导致按品牌统计的历史数据与当时录入口径不一致。</p>
     *
     * <p>锁定时对「传入值与原值相同」保持静默通过，仅在确实想改成别的品牌时才报 3015：
     * 前端表单整表提交会回传 brandId，若一律报错会造成正常保存失败。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VehicleModelVO updateProfile(Long id, VehicleModelForm form) {
        VehicleModel model = requireModel(id);
        validateRanges(form.getPriceMin(), form.getPriceMax(),
                form.getStockAlertMin(), form.getStockAlertMax());

        Long targetBrandId = form.getBrandId();
        boolean brandChanged = targetBrandId != null && !targetBrandId.equals(model.getBrandId());
        if (brandChanged) {
            long vehicleCount = vehicleReferenceService.countByModelId(id);
            if (vehicleCount > 0) {
                log.warn("拒绝变更车型所属品牌：modelId={}, 已被 {} 辆车引用", id, vehicleCount);
                throw new BizException(ResultCode.MODEL_BRAND_LOCKED,
                        String.format("该车型已被 %d 辆车引用，不允许变更所属品牌", vehicleCount));
            }
            // 允许改品牌时，目标品牌必须存在
            requireBrand(targetBrandId);
        }

        String modelName = form.getModelName().trim();
        // 改名或改品牌都需重新校验唯一性（唯一键是 brand_id + model_name），排除自身
        Long effectiveBrandId = brandChanged ? targetBrandId : model.getBrandId();
        ensureNameAvailable(effectiveBrandId, modelName, id);

        model.setBrandId(effectiveBrandId);
        model.setModelName(modelName);
        model.setPriceMin(form.getPriceMin());
        model.setPriceMax(form.getPriceMax());
        model.setStockAlertMin(form.getStockAlertMin());
        model.setStockAlertMax(form.getStockAlertMax());
        model.setRemark(form.getRemark());
        // 不改 status：停用是独立业务动作，走 patchStatus
        this.updateById(model);

        log.info("修改车型：modelId={}, brandId={}, modelName={}, 操作人={}",
                id, effectiveBrandId, modelName, UserContext.getUserId());
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VehicleModelVO patchStatus(Long id, StatusPatchForm form) {
        VehicleModel model = requireModel(id);
        EnableStatus target = EnableStatus.ofNullable(form.getStatus());
        if (target == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "状态只能为 0（停用）或 1（启用）");
        }

        model.setStatus(target);
        this.updateById(model);

        // 与所属品牌状态互不影响（契约 §四.6）
        log.info("车型{}：modelId={}, 操作人={}", target == EnableStatus.ENABLED ? "启用" : "停用",
                id, UserContext.getUserId());
        return getDetail(id);
    }

    /** 逻辑删除车型：被车辆引用时拒绝（FR-9.6，只能停用） */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        VehicleModel model = requireModel(id);
        long vehicleCount = vehicleReferenceService.countByModelId(id);
        if (vehicleCount > 0) {
            log.warn("拒绝删除车型：modelId={}, 已被 {} 辆车引用", id, vehicleCount);
            throw new BizException(ResultCode.MODEL_IN_USE,
                    String.format("该车型已被 %d 辆车引用，只能停用", vehicleCount));
        }

        this.removeById(id);
        log.info("删除车型（逻辑删除）：modelId={}, modelName={}, 操作人={}",
                id, model.getModelName(), UserContext.getUserId());
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    /** 取车型，不存在抛 3002 */
    private VehicleModel requireModel(Long id) {
        VehicleModel model = this.getById(id);
        if (model == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "车型不存在或已被删除");
        }
        return model;
    }

    /** 校验品牌存在且未删除 */
    private Brand requireBrand(Long brandId) {
        Brand brand = brandId == null ? null : brandMapper.selectById(brandId);
        if (brand == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "所属品牌不存在或已被删除");
        }
        return brand;
    }

    /**
     * 区间校验：指导价与预警阈值都要求下限不大于上限。
     *
     * <p>数据库层已有 CHECK 约束（ck_model_price、ck_model_alert），此处仍显式校验：
     * 撞 CHECK 会抛 SQLException 被全局处理器转成 500「系统繁忙」，用户看不到可读提示。</p>
     *
     * <p>金额比较用 {@code compareTo} 而非 {@code equals}：后者会比较 scale，
     * 100.0 与 100.00 会被判为不等（CLAUDE.md 2.9）。</p>
     */
    private void validateRanges(BigDecimal priceMin, BigDecimal priceMax,
                                Integer alertMin, Integer alertMax) {
        if (priceMin != null && priceMax != null && priceMin.compareTo(priceMax) > 0) {
            throw new BizException(ResultCode.PRICE_RANGE_INVALID);
        }
        if (alertMin != null && alertMax != null && alertMin > alertMax) {
            throw new BizException(ResultCode.ALERT_RANGE_INVALID);
        }
    }

    /** 同品牌下车型名唯一；excludeId 非空时排除自身 */
    private void ensureNameAvailable(Long brandId, String modelName, Long excludeId) {
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<VehicleModel>()
                .eq(VehicleModel::getBrandId, brandId)
                .eq(VehicleModel::getModelName, modelName)
                .ne(excludeId != null, VehicleModel::getId, excludeId));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.MODEL_NAME_DUPLICATED);
        }
    }

    /**
     * 填充实际生效的预警阈值与状态名（FR-9.7：未配置时用系统默认值兜底）。
     *
     * <p>由后端统一算好下发，避免前端各页面自行读一份默认值配置而与后端漂移。</p>
     */
    private void applyDefaults(VehicleModelVO vo) {
        AppProperties.Stock stock = appProperties.getStock();
        vo.setEffectiveAlertMin(vo.getStockAlertMin() != null
                ? vo.getStockAlertMin() : stock.getDefaultAlertMin());
        vo.setEffectiveAlertMax(vo.getStockAlertMax() != null
                ? vo.getStockAlertMax() : stock.getDefaultAlertMax());
        EnableStatus status = EnableStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
    }
}
