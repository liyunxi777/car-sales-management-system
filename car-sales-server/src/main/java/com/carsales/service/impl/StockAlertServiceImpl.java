package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.AlertHandleStatus;
import com.carsales.common.enums.AlertType;
import com.carsales.common.enums.BizType;
import com.carsales.common.enums.EventType;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.StockAlertHandleForm;
import com.carsales.dto.StockAlertQuery;
import com.carsales.entity.StockAlert;
import com.carsales.mapper.StockAlertMapper;
import com.carsales.service.StockAlertService;
import com.carsales.service.VehicleModelService;
import com.carsales.websocket.MessagePushService;
import com.carsales.vo.StockAlertVO;
import com.carsales.vo.VehicleModelVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存预警服务实现（FR-4.3 / FR-4.4）。契约见 docs/api/05-车辆档案与库存-接口契约.md。
 *
 * <p>阈值取车型的 {@code effectiveAlertMin/Max}（后端已按系统默认值兜底），
 * 本服务不再自行读默认配置，避免两处口径漂移。</p>
 */
@Slf4j
@Service
public class StockAlertServiceImpl extends ServiceImpl<StockAlertMapper, StockAlert>
        implements StockAlertService {

    private final VehicleModelService vehicleModelService;
    private final MessagePushService messagePushService;

    public StockAlertServiceImpl(VehicleModelService vehicleModelService,
                                 MessagePushService messagePushService) {
        this.vehicleModelService = vehicleModelService;
        this.messagePushService = messagePushService;
    }

    @Override
    public PageResult<StockAlertVO> pageQuery(StockAlertQuery query) {
        IPage<StockAlertVO> page = baseMapper.selectAlertPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        List<StockAlertVO> records = page.getRecords();
        if (records == null || records.isEmpty()) {
            return PageResult.empty(page.getCurrent(), page.getSize());
        }
        records.forEach(this::applyNames);
        return PageResult.of(page.getTotal(), records, page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StockAlertVO handle(Long id, StockAlertHandleForm form) {
        StockAlert alert = requireAlert(id);
        if (alert.getHandleStatus() == AlertHandleStatus.HANDLED) {
            throw new BizException(ResultCode.STOCK_ALERT_ALREADY_HANDLED);
        }
        alert.setHandleStatus(AlertHandleStatus.HANDLED);
        alert.setHandledBy(UserContext.requireUserId());
        alert.setHandledTime(LocalDateTime.now());
        alert.setRemark(form.getRemark());
        this.updateById(alert);

        log.info("库存预警标记已处理：alertId={}, 操作人={}", id, UserContext.getUserId());
        StockAlertVO vo = baseMapper.selectAlertDetail(id);
        applyNames(vo);
        return vo;
    }

    @Override
    public void refreshAlert(Long modelId, int inStockCount) {
        VehicleModelVO model = vehicleModelService.getDetail(modelId);
        int min = model.getEffectiveAlertMin() == null ? 0 : model.getEffectiveAlertMin();
        int max = model.getEffectiveAlertMax() == null ? Integer.MAX_VALUE : model.getEffectiveAlertMax();

        LocalDateTime now = LocalDateTime.now();
        if (inStockCount < min) {
            baseMapper.upsertAlert(modelId, AlertType.BELOW_MIN.getCode(), inStockCount, min, now, null);
            pushStockAlert(model, inStockCount, true);
        } else if (inStockCount > max) {
            baseMapper.upsertAlert(modelId, AlertType.ABOVE_MAX.getCode(), inStockCount, max, now, null);
            pushStockAlert(model, inStockCount, false);
        }
        // 正常区间不落预警；已存在的历史预警由人工标记处理
    }

    /** 推送库存预警（事务提交后触发；→ 管理员 + 库存管理员） */
    private void pushStockAlert(VehicleModelVO model, int inStockCount, boolean belowMin) {
        String content = "车型「" + model.getModelName() + "」库存"
                + (belowMin ? "低于下限" : "高于上限") + "，当前在库 " + inStockCount + " 台";
        messagePushService.runAfterCommit(() -> {
            messagePushService.pushToRole(Role.ADMIN, EventType.STOCK_ALERT, "库存预警",
                    content, BizType.VEHICLE_MODEL, model.getId());
            messagePushService.pushToRole(Role.STOCK, EventType.STOCK_ALERT, "库存预警",
                    content, BizType.VEHICLE_MODEL, model.getId());
        });
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private StockAlert requireAlert(Long id) {
        StockAlert alert = this.getById(id);
        if (alert == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "库存预警不存在或已被删除");
        }
        return alert;
    }

    /** 译码：预警类型 / 处理状态名称 */
    private void applyNames(StockAlertVO vo) {
        AlertType type = AlertType.ofNullable(vo.getAlertType());
        vo.setAlertTypeName(type == null ? null : type.getDesc());
        AlertHandleStatus status = AlertHandleStatus.ofNullable(vo.getHandleStatus());
        vo.setHandleStatusName(status == null ? null : status.getDesc());
    }
}
