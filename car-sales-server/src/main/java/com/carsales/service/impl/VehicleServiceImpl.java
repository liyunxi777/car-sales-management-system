package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.EnableStatus;
import com.carsales.common.enums.FuelType;
import com.carsales.common.enums.GearboxType;
import com.carsales.common.enums.StockChangeReason;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.VehicleForm;
import com.carsales.dto.VehicleQuery;
import com.carsales.entity.StockLog;
import com.carsales.entity.Vehicle;
import com.carsales.mapper.StockLogMapper;
import com.carsales.mapper.VehicleMapper;
import com.carsales.service.StockAlertService;
import com.carsales.service.VehicleModelService;
import com.carsales.service.VehicleService;
import com.carsales.vo.StockSummaryVO;
import com.carsales.vo.VehicleModelVO;
import com.carsales.vo.VehicleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 车辆档案服务实现（FR-2.x / FR-4.x）。契约见 docs/api/05-车辆档案与库存-接口契约.md。
 *
 * <p>跨模块：车型校验走 {@link VehicleModelService}；预警刷新走 {@link StockAlertService}，
 * 不直接注入他模块 Mapper（CLAUDE.md 2.1）。</p>
 */
@Slf4j
@Service
public class VehicleServiceImpl extends ServiceImpl<VehicleMapper, Vehicle> implements VehicleService {

    private final StockLogMapper stockLogMapper;
    private final VehicleModelService vehicleModelService;
    private final StockAlertService stockAlertService;

    public VehicleServiceImpl(StockLogMapper stockLogMapper,
                              VehicleModelService vehicleModelService,
                              StockAlertService stockAlertService) {
        this.stockLogMapper = stockLogMapper;
        this.vehicleModelService = vehicleModelService;
        this.stockAlertService = stockAlertService;
    }

    @Override
    public PageResult<VehicleVO> pageQuery(VehicleQuery query) {
        IPage<VehicleVO> page = baseMapper.selectVehiclePage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        List<VehicleVO> records = page.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.empty(page.getCurrent(), page.getSize());
        }
        records.forEach(this::applyNames);
        return PageResult.of(page.getTotal(), records, page.getCurrent(), page.getSize());
    }

    @Override
    public VehicleVO getDetail(Long id) {
        VehicleVO vo = baseMapper.selectVehicleDetail(id);
        if (vo == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "车辆不存在或已被删除");
        }
        applyNames(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VehicleVO create(VehicleForm form) {
        Long modelId = form.getModelId();
        requireEnabledModel(modelId);
        String vinCode = normalizeVin(form.getVinCode());
        // 显式查重而非依赖唯一索引 uk_vehicle_vin：撞索引会转 500，用户看不到可读提示
        ensureVinAvailable(vinCode, null);

        Vehicle vehicle = new Vehicle();
        vehicle.setModelId(modelId);
        vehicle.setVinCode(vinCode);
        vehicle.setColor(form.getColor().trim());
        vehicle.setFuelType(requireFuelType(form.getFuelType()));
        vehicle.setGearboxType(requireGearboxType(form.getGearboxType()));
        vehicle.setGuidePrice(form.getGuidePrice());
        vehicle.setSalePrice(form.getSalePrice());
        vehicle.setEngineNo(form.getEngineNo());
        vehicle.setProduceDate(form.getProduceDate());
        vehicle.setInboundDate(form.getInboundDate());
        // 录入即入库（FR-4.1）：状态由服务端固定为「在库」，不接受前端传值
        vehicle.setStatus(VehicleStatus.IN_STOCK);
        vehicle.setRemark(form.getRemark());
        this.save(vehicle);

        // 库存变动日志（FR-4.5）：入库
        StockLog logEntry = new StockLog();
        logEntry.setVehicleId(vehicle.getId());
        logEntry.setBeforeStatus(null);
        logEntry.setAfterStatus(VehicleStatus.IN_STOCK);
        logEntry.setReason(StockChangeReason.INBOUND);
        stockLogMapper.insert(logEntry);

        log.info("新增车辆入库：vehicleId={}, modelId={}, vinCode={}, 操作人={}",
                vehicle.getId(), modelId, vinCode, UserContext.getUserId());

        // 入库后刷新该车型库存预警（FR-4.3）
        refreshAlertFor(modelId);
        return getDetail(vehicle.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VehicleVO update(Long id, VehicleForm form) {
        Vehicle vehicle = requireVehicle(id);
        Long newModelId = form.getModelId();
        requireEnabledModel(newModelId);

        // VIN 不可改（FR-2.6）：回传原值静默通过，确实想改才报 3011
        if (form.getVinCode() != null && !form.getVinCode().trim().isEmpty()
                && !normalizeVin(form.getVinCode()).equals(vehicle.getVinCode())) {
            throw new BizException(ResultCode.VIN_IMMUTABLE);
        }

        Long oldModelId = vehicle.getModelId();
        vehicle.setModelId(newModelId);
        vehicle.setColor(form.getColor().trim());
        vehicle.setFuelType(requireFuelType(form.getFuelType()));
        vehicle.setGearboxType(requireGearboxType(form.getGearboxType()));
        vehicle.setGuidePrice(form.getGuidePrice());
        vehicle.setSalePrice(form.getSalePrice());
        vehicle.setEngineNo(form.getEngineNo());
        vehicle.setProduceDate(form.getProduceDate());
        vehicle.setInboundDate(form.getInboundDate());
        vehicle.setRemark(form.getRemark());
        // 不改 status：库存状态变更走订单流程（二期）
        this.updateById(vehicle);

        log.info("修改车辆：vehicleId={}, modelId={}, 操作人={}", id, newModelId, UserContext.getUserId());

        // 车型变更时，新旧车型的在库数量都变化，两边的预警都要刷新
        refreshAlertFor(newModelId);
        if (!newModelId.equals(oldModelId)) {
            refreshAlertFor(oldModelId);
        }
        return getDetail(id);
    }

    /** 删除：仅 ADMIN；已售不可删（FR-2.6） */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Vehicle vehicle = requireVehicle(id);
        if (vehicle.getStatus() == VehicleStatus.SOLD) {
            throw new BizException(ResultCode.VEHICLE_NOT_DELETABLE);
        }
        this.removeById(id);
        log.info("删除车辆（逻辑删除）：vehicleId={}, vinCode={}, 操作人={}",
                id, vehicle.getVinCode(), UserContext.getUserId());
    }

    @Override
    public List<StockSummaryVO> stockSummary() {
        List<StockSummaryVO> list = baseMapper.selectStockSummary();
        return list == null ? List.of() : list;
    }

    @Override
    public boolean occupyVehicle(Long id) {
        return baseMapper.occupyVehicle(id) > 0;
    }

    @Override
    public void releaseVehicle(Long id) {
        baseMapper.releaseVehicle(id);
    }

    @Override
    public void markVehicleSold(Long id) {
        if (baseMapper.markVehicleSold(id) == 0) {
            throw new BizException(ResultCode.VEHICLE_SOLD_OR_RESERVED, "车辆当前不在已预定状态，无法置为已售");
        }
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private Vehicle requireVehicle(Long id) {
        Vehicle vehicle = this.getById(id);
        if (vehicle == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "车辆不存在或已被删除");
        }
        return vehicle;
    }

    /** 校验车型存在且启用（FR-2.7：品牌车型从分类中选择，不允许手输） */
    private void requireEnabledModel(Long modelId) {
        VehicleModelVO model = vehicleModelService.getDetail(modelId); // 不存在抛 3002
        if (model.getStatus() == null || model.getStatus() != EnableStatus.ENABLED.getCode()) {
            throw new BizException(ResultCode.PARAM_INVALID, "该车型已停用，不能录入车辆");
        }
    }

    private void ensureVinAvailable(String vinCode, Long excludeId) {
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<Vehicle>()
                .eq(Vehicle::getVinCode, vinCode)
                .ne(excludeId != null, Vehicle::getId, excludeId));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.VIN_DUPLICATED, "VIN 已存在：" + vinCode);
        }
    }

    /** VIN 统一转大写后存储，避免大小写不一致导致唯一性失守 */
    private String normalizeVin(String vinCode) {
        return vinCode == null ? null : vinCode.trim().toUpperCase();
    }

    private FuelType requireFuelType(Integer code) {
        FuelType type = FuelType.ofNullable(code);
        if (type == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "燃油类型编码无效");
        }
        return type;
    }

    private GearboxType requireGearboxType(Integer code) {
        GearboxType type = GearboxType.ofNullable(code);
        if (type == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "变速箱类型编码无效");
        }
        return type;
    }

    /** 统计车型在库数量并刷新预警 */
    private void refreshAlertFor(Long modelId) {
        long inStock = baseMapper.selectCount(new LambdaQueryWrapper<Vehicle>()
                .eq(Vehicle::getModelId, modelId)
                .eq(Vehicle::getStatus, VehicleStatus.IN_STOCK));
        stockAlertService.refreshAlert(modelId, (int) inStock);
    }

    /** 译码：燃油/变速箱/库存状态名称 */
    private void applyNames(VehicleVO vo) {
        FuelType fuel = FuelType.ofNullable(vo.getFuelType());
        vo.setFuelTypeName(fuel == null ? null : fuel.getDesc());
        GearboxType gearbox = GearboxType.ofNullable(vo.getGearboxType());
        vo.setGearboxTypeName(gearbox == null ? null : gearbox.getDesc());
        VehicleStatus status = VehicleStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
    }
}
