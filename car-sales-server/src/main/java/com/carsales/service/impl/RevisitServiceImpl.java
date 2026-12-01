package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.FollowWay;
import com.carsales.common.enums.BizType;
import com.carsales.common.enums.EventType;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.Satisfaction;
import com.carsales.common.enums.VisitTaskStatus;
import com.carsales.common.enums.VisitType;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.RevisitRecordForm;
import com.carsales.dto.RevisitRecordQuery;
import com.carsales.dto.RevisitTaskQuery;
import com.carsales.entity.RevisitRecord;
import com.carsales.entity.RevisitTask;
import com.carsales.entity.SalesOrder;
import com.carsales.mapper.RevisitRecordMapper;
import com.carsales.mapper.RevisitTaskMapper;
import com.carsales.service.RevisitService;
import com.carsales.service.SalesOrderService;
import com.carsales.websocket.MessagePushService;
import com.carsales.vo.RevisitRecordVO;
import com.carsales.vo.RevisitTaskVO;
import com.carsales.vo.SalesOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 售后回访服务实现（FR-7.1 ~ FR-7.5）。
 *
 * <p>权限模型（需求 3.2 矩阵）：ADMIN 查（全部）；SALES 增/查（本人订单）；
 * FINANCE 查（全部）；STOCK 无权限（Controller 拦截）。数据归属（SALES 本人）在 Service 层校验。</p>
 *
 * <p>任务状态机（VisitTaskStatus）：待回访(1) --登记回访--> 已回访待关闭(2) --关闭--> 已关闭(3)。
 * 「不满意」或「需跟进」的回访保持「已回访待关闭」，可追加后续回访直至关闭（FR-7.5）。</p>
 */
@Slf4j
@Service
public class RevisitServiceImpl extends ServiceImpl<RevisitTaskMapper, RevisitTask>
        implements RevisitService {

    /** 回访间隔天数：交车日期 + 7 天生成计划回访日期 */
    private static final int REVISIT_INTERVAL_DAYS = 7;

    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RevisitRecordMapper revisitRecordMapper;
    private final SalesOrderService salesOrderService;
    private final MessagePushService messagePushService;

    public RevisitServiceImpl(RevisitRecordMapper revisitRecordMapper,
                              @Lazy SalesOrderService salesOrderService,
                              MessagePushService messagePushService) {
        this.revisitRecordMapper = revisitRecordMapper;
        this.salesOrderService = salesOrderService;
        this.messagePushService = messagePushService;
    }

    @Override
    public PageResult<RevisitTaskVO> pageTasks(RevisitTaskQuery query) {
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }
        IPage<RevisitTaskVO> page = baseMapper.selectTaskPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::enrichTask);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    public RevisitTaskVO getTaskDetail(Long id) {
        RevisitTask task = requireTask(id);
        checkTaskViewPermission(task);

        RevisitTaskVO vo = baseMapper.selectTaskDetail(id);
        if (vo == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND);
        }
        enrichTask(vo);
        List<RevisitRecordVO> records = revisitRecordMapper.selectByTask(id);
        records.forEach(this::enrichRecord);
        vo.setRecords(records);
        return vo;
    }

    @Override
    public PageResult<RevisitRecordVO> pageRecords(RevisitRecordQuery query) {
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }
        IPage<RevisitRecordVO> page = revisitRecordMapper.selectRecordPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::enrichRecord);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RevisitRecordVO addRecord(RevisitRecordForm form) {
        LoginUser user = UserContext.require();

        // 订单校验：存在、已完成且已交车（FR-7.1）
        SalesOrderVO order = salesOrderService.getDetail(form.getOrderId());
        if (order == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND);
        }
        if (order.getStatus() != OrderStatus.COMPLETED.getCode() || order.getDelivered() == null
                || order.getDelivered() != 1) {
            throw new BizException(ResultCode.PARAM_INVALID, "仅已完成且已交车的订单可登记回访");
        }
        checkOrderOwnPermission(user, order.getSalesId());

        RevisitTask task = null;
        if (form.getTaskId() != null) {
            task = requireTask(form.getTaskId());
            if (!task.getOrderId().equals(form.getOrderId())) {
                throw new BizException(ResultCode.PARAM_INVALID, "回访任务与订单不匹配");
            }
            if (task.getStatus() == VisitTaskStatus.CLOSED) {
                throw new BizException(ResultCode.REVISIT_TASK_STATUS_NOT_ALLOWED);
            }
            checkTaskViewPermission(task);
        }

        // 插入回访记录
        RevisitRecord record = new RevisitRecord();
        record.setTaskId(form.getTaskId());
        record.setOrderId(form.getOrderId());
        record.setCustomerId(order.getCustomerId());
        record.setVisitBy(user.getId());
        record.setVisitWay(resolveFollowWay(form.getVisitWay()));
        record.setVisitType(resolveVisitType(form.getVisitType()));
        record.setContent(form.getContent().trim());
        record.setSatisfaction(Satisfaction.ofNullable(form.getSatisfaction()));
        record.setNeedFollow(form.getNeedFollow() == null ? 0 : form.getNeedFollow());
        record.setVisitTime(parseDateTime(form.getVisitTime()));
        revisitRecordMapper.insert(record);

        // 任务状态联动：待回访/已回访待关闭 → 已回访待关闭（FR-7.5）
        if (task != null) {
            task.setStatus(VisitTaskStatus.VISITED);
            task.setLastRecordId(record.getId());
            task.setVisitCount(task.getVisitCount() == null ? 1 : task.getVisitCount() + 1);
            this.updateById(task);
        }

        log.info("登记回访：orderId={}, taskId={}, recordId={}, 操作人={}",
                form.getOrderId(), form.getTaskId(), record.getId(), user.getId());

        return toRecordVO(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeTask(Long id) {
        LoginUser user = UserContext.require();
        RevisitTask task = requireTask(id);
        checkTaskEditPermission(user, task);
        if (task.getStatus() != VisitTaskStatus.VISITED) {
            throw new BizException(ResultCode.REVISIT_TASK_STATUS_NOT_ALLOWED);
        }

        task.setStatus(VisitTaskStatus.CLOSED);
        task.setCloseTime(LocalDateTime.now());
        task.setCloseBy(user.getId());
        // version 乐观锁：并发重复关闭时影响行数为 0 抛冲突
        int updated = baseMapper.updateById(task);
        if (updated == 0) {
            throw new BizException(ResultCode.DATA_VERSION_CONFLICT);
        }
        log.info("关闭回访任务：taskId={}, 操作人={}", id, user.getId());
    }

    @Override
    public void createTaskForDelivery(SalesOrder order) {
        // 幂等：一单仅一条任务（uk_revisit_order 兜底）
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<RevisitTask>()
                .eq(RevisitTask::getOrderId, order.getId()));
        if (exists != null && exists > 0) {
            return;
        }
        RevisitTask task = new RevisitTask();
        task.setOrderId(order.getId());
        task.setCustomerId(order.getCustomerId());
        task.setSalesId(order.getSalesId());
        task.setStatus(VisitTaskStatus.PENDING);
        LocalDate base = order.getDeliveryDate() != null ? order.getDeliveryDate() : LocalDate.now();
        task.setPlanVisitDate(base.plusDays(REVISIT_INTERVAL_DAYS));
        task.setVisitCount(0);
        this.save(task);
        log.info("生成待回访任务：taskId={}, orderId={}, planVisitDate={}",
                task.getId(), order.getId(), task.getPlanVisitDate());
        // 推送：待回访任务生成 → 订单创建人（事务提交后触发）
        messagePushService.runAfterCommit(() -> messagePushService.push(
                order.getSalesId(), EventType.REVISIT_TASK_CREATED, "回访任务已创建",
                "订单 " + order.getOrderNo() + " 已生成待回访任务，计划 " + task.getPlanVisitDate(),
                BizType.REVISIT_TASK, task.getId()));
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private RevisitTask requireTask(Long id) {
        RevisitTask task = this.getById(id);
        if (task == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND);
        }
        return task;
    }

    /** 任务查看权限：ADMIN/FINANCE 全部、SALES 本人 */
    private void checkTaskViewPermission(RevisitTask task) {
        LoginUser user = UserContext.require();
        if (user.isAdmin() || user.getRole() == Role.FINANCE) {
            return;
        }
        if (user.getRole() == Role.SALES && task.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 任务编辑/关闭权限：ADMIN 全部、SALES 本人 */
    private void checkTaskEditPermission(LoginUser user, RevisitTask task) {
        if (user.isAdmin()) {
            return;
        }
        if (user.getRole() == Role.SALES && task.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 订单归属校验：SALES 仅本人订单，ADMIN 全部 */
    private void checkOrderOwnPermission(LoginUser user, Long orderSalesId) {
        if (user.isAdmin()) {
            return;
        }
        if (user.getRole() == Role.SALES && orderSalesId != null && orderSalesId.equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    private FollowWay resolveFollowWay(Integer code) {
        FollowWay result = FollowWay.ofNullable(code);
        if (result == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的回访方式");
        }
        return result;
    }

    private VisitType resolveVisitType(Integer code) {
        VisitType result = VisitType.ofNullable(code);
        if (result == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的回访类型");
        }
        return result;
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(value, DATETIME_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new BizException(ResultCode.PARAM_INVALID, "时间格式不正确：" + value);
        }
    }

    private RevisitRecordVO toRecordVO(RevisitRecord record) {
        RevisitRecordVO vo = new RevisitRecordVO();
        vo.setId(record.getId());
        vo.setTaskId(record.getTaskId());
        vo.setOrderId(record.getOrderId());
        vo.setCustomerId(record.getCustomerId());
        vo.setVisitBy(record.getVisitBy());
        vo.setVisitTime(record.getVisitTime());
        vo.setVisitWay(record.getVisitWay() == null ? null : record.getVisitWay().getCode());
        vo.setVisitWayName(record.getVisitWay() == null ? null : record.getVisitWay().getDesc());
        vo.setVisitType(record.getVisitType() == null ? null : record.getVisitType().getCode());
        vo.setVisitTypeName(record.getVisitType() == null ? null : record.getVisitType().getDesc());
        vo.setContent(record.getContent());
        vo.setSatisfaction(record.getSatisfaction() == null ? null : record.getSatisfaction().getCode());
        vo.setSatisfactionName(record.getSatisfaction() == null ? null : record.getSatisfaction().getDesc());
        vo.setNeedFollow(record.getNeedFollow());
        return vo;
    }

    /** 任务 VO 枚举译码 */
    private void enrichTask(RevisitTaskVO vo) {
        if (vo == null) {
            return;
        }
        VisitTaskStatus status = VisitTaskStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
    }

    /** 回访记录 VO 枚举译码 */
    private void enrichRecord(RevisitRecordVO vo) {
        if (vo == null) {
            return;
        }
        FollowWay way = FollowWay.ofNullable(vo.getVisitWay());
        vo.setVisitWayName(way == null ? null : way.getDesc());
        VisitType type = VisitType.ofNullable(vo.getVisitType());
        vo.setVisitTypeName(type == null ? null : type.getDesc());
        Satisfaction satisfaction = Satisfaction.ofNullable(vo.getSatisfaction());
        vo.setSatisfactionName(satisfaction == null ? null : satisfaction.getDesc());
    }
}
