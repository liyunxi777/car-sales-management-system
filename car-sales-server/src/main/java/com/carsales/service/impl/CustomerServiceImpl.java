package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.CustomerSource;
import com.carsales.common.enums.CustomerStatus;
import com.carsales.common.enums.FollowWay;
import com.carsales.common.enums.Gender;
import com.carsales.common.enums.IntentLevel;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.CustomerAssignForm;
import com.carsales.dto.CustomerForm;
import com.carsales.dto.CustomerQuery;
import com.carsales.dto.FollowRecordForm;
import com.carsales.dto.FollowRecordQuery;
import com.carsales.entity.Customer;
import com.carsales.entity.Employee;
import com.carsales.entity.FollowRecord;
import com.carsales.mapper.CustomerMapper;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.mapper.FollowRecordMapper;
import com.carsales.service.CustomerService;
import com.carsales.vo.CustomerVO;
import com.carsales.vo.FollowRecordVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 客户与跟进服务实现（需求 5.3，FR-3.1 ~ FR-3.8）。
 *
 * <p>权限模型（需求 3.2 矩阵）：
 * <ul>
 *   <li>客户档案：ADMIN 增/改/删/查（全部）；SALES 增/改/查（本人）；STOCK/FINANCE 只读（全部）。</li>
 *   <li>跟进记录：ADMIN 查（全部）；SALES 增/改/查（本人客户）；FINANCE 查；STOCK 无权限。</li>
 * </ul>
 * 角色维度由 Controller 的 {@code @RequireRole} 拦截；数据归属（SALES 本人）在 Service 层显式校验
 * （CLAUDE.md 2.6：拦截器管角色，管不了数据归属）。</p>
 */
@Slf4j
@Service
public class CustomerServiceImpl extends ServiceImpl<CustomerMapper, Customer> implements CustomerService {

    private final FollowRecordMapper followRecordMapper;
    private final EmployeeMapper employeeMapper;

    public CustomerServiceImpl(FollowRecordMapper followRecordMapper, EmployeeMapper employeeMapper) {
        this.followRecordMapper = followRecordMapper;
        this.employeeMapper = employeeMapper;
    }

    @Override
    public PageResult<CustomerVO> pageQuery(CustomerQuery query) {
        // 跟进到期筛选先校验（非法值直接 3001，不能静默退化为全量查询）
        String followDue = normalizeFollowDue(query.getFollowDue());
        query.setFollowDue(followDue);

        // 今日待跟进/已逾期只针对「跟进中」客户（FR-3.6）：
        // 强制 status=1 同时排除已成交/已流失，前端传入的 status 被覆盖
        if (followDue != null) {
            query.setStatus(CustomerStatus.FOLLOWING.getCode());
        }

        // SALES 数据范围：仅本人客户（FR-3.4），前端传入的 salesId 无效
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }

        FollowDueRange range = resolveFollowDueRange(followDue);
        IPage<CustomerVO> page = baseMapper.selectCustomerPage(
                Page.of(query.getPageNum(), query.getPageSize()), query, range.getStart(), range.getEnd());
        page.getRecords().forEach(this::enrichCustomer);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    public CustomerVO getDetail(Long id) {
        Customer customer = requireCustomer(id);
        checkCustomerViewPermission(customer);

        CustomerVO vo = baseMapper.selectCustomerDetail(id);
        enrichCustomer(vo);
        // STOCK 无跟进记录权限（需求 3.2），详情不填充跟进
        if (UserContext.require().getRole() != Role.STOCK) {
            List<FollowRecordVO> followUps = followRecordMapper.selectByCustomer(id);
            followUps.forEach(this::enrichFollow);
            vo.setFollowUps(followUps);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerVO create(CustomerForm form) {
        LoginUser user = UserContext.require();

        // 归属人解析：SALES 强制本人（FR-3.3）；ADMIN 用传入值（空则本人）
        Long salesId = resolveSalesId(user, form.getSalesId());
        ensureEmployeeExists(salesId);

        String phone = form.getPhone().trim();
        ensurePhoneAvailable(phone, salesId, null);

        Customer customer = new Customer();
        customer.setName(form.getName().trim());
        customer.setGender(Gender.ofNullable(form.getGender()));
        customer.setPhone(phone);
        customer.setIntentBrandId(form.getIntentBrandId());
        customer.setIntentModelId(form.getIntentModelId());
        customer.setIntentLevel(normalizeIntentLevel(form.getIntentLevel()));
        customer.setSource(resolveSource(form.getSource()));
        // 状态由业务驱动：新增固定「跟进中」，成交由订单收款确认写入
        customer.setStatus(CustomerStatus.FOLLOWING);
        customer.setSalesId(salesId);
        customer.setNextFollowTime(parseDateTime(form.getNextFollowTime()));
        customer.setRemark(form.getRemark());

        this.save(customer);
        log.info("新增客户：customerId={}, name={}, salesId={}, 操作人={}",
                customer.getId(), customer.getName(), salesId, user.getId());

        return baseMapper.selectCustomerDetail(customer.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerVO update(Long id, CustomerForm form) {
        LoginUser user = UserContext.require();
        Customer customer = requireCustomer(id);
        checkCustomerEditPermission(user, customer);

        String phone = form.getPhone().trim();
        // 手机号唯一性（同一销售名下，排除自身）
        ensurePhoneAvailable(phone, customer.getSalesId(), id);

        customer.setName(form.getName().trim());
        customer.setGender(Gender.ofNullable(form.getGender()));
        customer.setPhone(phone);
        customer.setIntentBrandId(form.getIntentBrandId());
        customer.setIntentModelId(form.getIntentModelId());
        customer.setIntentLevel(normalizeIntentLevel(form.getIntentLevel()));
        customer.setSource(resolveSource(form.getSource()));
        customer.setNextFollowTime(parseDateTime(form.getNextFollowTime()));
        customer.setRemark(form.getRemark());
        // 不更新 salesId（归属转移走 assign）、不更新 status（业务驱动）

        this.updateById(customer);
        log.info("修改客户：customerId={}, 操作人={}", id, user.getId());

        return baseMapper.selectCustomerDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LoginUser user = UserContext.require();
        Customer customer = requireCustomer(id);
        checkCustomerEditPermission(user, customer);

        Long orderCount = baseMapper.countOrderByCustomer(id);
        if (orderCount != null && orderCount > 0) {
            throw new BizException(ResultCode.CUSTOMER_NOT_DELETABLE);
        }

        this.removeById(id); // 逻辑删除
        log.info("删除客户：customerId={}, 操作人={}", id, user.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerVO assign(Long id, CustomerAssignForm form) {
        LoginUser user = UserContext.require();
        if (!user.isAdmin()) {
            throw new ForbiddenException(ResultCode.ROLE_NOT_ALLOWED);
        }

        Customer customer = requireCustomer(id);
        Long targetSalesId = form.getSalesId();
        ensureEmployeeExists(targetSalesId);
        // 目标销售名下手机号冲突校验（排除自身）
        ensurePhoneAvailable(customer.getPhone(), targetSalesId, id);

        Long originSalesId = customer.getSalesId();
        customer.setSalesId(targetSalesId);
        this.updateById(customer);

        log.info("转移客户归属：customerId={}, salesId {} -> {}, 操作人={}",
                id, originSalesId, targetSalesId, user.getId());

        return baseMapper.selectCustomerDetail(id);
    }

    @Override
    public List<FollowRecordVO> listFollowUps(Long customerId) {
        Customer customer = requireCustomer(customerId);
        checkCustomerViewPermission(customer);
        List<FollowRecordVO> list = followRecordMapper.selectByCustomer(customerId);
        list.forEach(this::enrichFollow);
        return list;
    }

    @Override
    public PageResult<FollowRecordVO> pageFollowUps(FollowRecordQuery query) {
        // SALES 数据范围：仅本人跟进记录（需求 3.2 矩阵「本人客户」），前端传入 salesId 无效
        LoginUser user = UserContext.require();
        if (user.getRole() == Role.SALES) {
            query.setSalesId(user.getId());
        }

        IPage<FollowRecordVO> page = followRecordMapper.selectFollowPage(
                Page.of(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::enrichFollow);
        return PageResult.of(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FollowRecordVO addFollowUp(Long customerId, FollowRecordForm form) {
        LoginUser user = UserContext.require();
        Customer customer = requireCustomer(customerId);
        checkCustomerEditPermission(user, customer);

        FollowRecord record = new FollowRecord();
        record.setCustomerId(customerId);
        record.setSalesId(user.getId());
        record.setFollowWay(resolveFollowWay(form.getFollowWay()));
        record.setContent(form.getContent().trim());
        LocalDateTime followTime = form.getFollowTime() == null || form.getFollowTime().isBlank()
                ? LocalDateTime.now() : parseDateTime(form.getFollowTime());
        LocalDateTime nextFollowTime = parseDateTime(form.getNextFollowTime());
        record.setFollowTime(followTime);
        record.setNextFollowTime(nextFollowTime);
        followRecordMapper.insert(record);

        // 回写客户下次跟进时间（FR-3.6 今日待跟进依据）
        if (nextFollowTime != null) {
            this.update(new LambdaUpdateWrapper<Customer>()
                    .eq(Customer::getId, customerId)
                    .set(Customer::getNextFollowTime, nextFollowTime));
        }

        log.info("新增跟进：customerId={}, followRecordId={}, 操作人={}",
                customerId, record.getId(), user.getId());

        return toFollowRecordVO(record, user.getName());
    }

    @Override
    public void markDealt(Long customerId) {
        this.update(new LambdaUpdateWrapper<Customer>()
                .eq(Customer::getId, customerId)
                .set(Customer::getStatus, CustomerStatus.DEALT));
        log.info("客户成交：customerId={}", customerId);
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 业务时区固定 Asia/Shanghai：避免服务器/数据库时区漂移导致「今日」口径不一致 */
    private static final ZoneId ZONE_SHANGHAI = ZoneId.of("Asia/Shanghai");

    /**
     * 校验并规范化 followDue：空返回 null；仅接受 TODAY / OVERDUE，其余抛 3001。
     */
    private String normalizeFollowDue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (FOLLOW_DUE_TODAY.equals(normalized) || FOLLOW_DUE_OVERDUE.equals(normalized)) {
            return normalized;
        }
        throw new BizException(ResultCode.PARAM_INVALID,
                "非法的跟进到期筛选：" + value + "（仅支持 TODAY / OVERDUE）");
    }

    /** 按业务时区的「今日」计算跟进到期区间 */
    static FollowDueRange resolveFollowDueRange(String followDue) {
        return resolveFollowDueRange(followDue, LocalDate.now(ZONE_SHANGHAI));
    }

    /**
     * 按指定基准日计算跟进到期区间（左闭右开，便于单测固定日期验证边界）：
     * <ul>
     *   <li>TODAY：[今日 00:00:00, 明日 00:00:00)；</li>
     *   <li>OVERDUE：(-∞, 今日 00:00:00)，即只有上界、不含今日 00:00:00；</li>
     *   <li>空/其它：不限（理论上其它值已被 {@link #normalizeFollowDue} 拦截）。</li>
     * </ul>
     */
    static FollowDueRange resolveFollowDueRange(String followDue, LocalDate today) {
        if (FOLLOW_DUE_TODAY.equals(followDue)) {
            return new FollowDueRange(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        }
        if (FOLLOW_DUE_OVERDUE.equals(followDue)) {
            return new FollowDueRange(null, today.atStartOfDay());
        }
        return new FollowDueRange(null, null);
    }

    /** 跟进到期时间区间（左闭右开；start 为 null 表示无下界） */
    static final class FollowDueRange {

        private final LocalDateTime start;
        private final LocalDateTime end;

        FollowDueRange(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }

        LocalDateTime getStart() {
            return start;
        }

        LocalDateTime getEnd() {
            return end;
        }

        /** 判断某时刻是否落在区间内（供单测覆盖边界归属） */
        boolean contains(LocalDateTime time) {
            if (start != null && time.isBefore(start)) {
                return false;
            }
            return end == null || time.isBefore(end);
        }
    }

    /**
     * 解析时间字符串（yyyy-MM-dd HH:mm:ss），空值返回 null，格式错误抛参数错误。
     *
     * <p>DTO 时间字段用 String 而非 LocalDateTime，规避 Jackson 日期反序列化
     * 在本机未生效的问题（LocalDateTime 默认只接受 ISO 带 T 格式）。</p>
     */
    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, DATETIME_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new BizException(ResultCode.PARAM_INVALID, "时间格式不正确：" + value);
        }
    }

    /** 取客户，不存在抛 3002 */
    private Customer requireCustomer(Long id) {
        Customer customer = this.getById(id);
        if (customer == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND);
        }
        return customer;
    }

    /**
     * 客户档案查看权限：ADMIN 全部、SALES 本人、STOCK/FINANCE 只读全部。
     */
    private void checkCustomerViewPermission(Customer customer) {
        LoginUser user = UserContext.require();
        if (user.isAdmin()) {
            return;
        }
        if (user.getRole() == Role.SALES && customer.getSalesId().equals(user.getId())) {
            return;
        }
        if (user.getRole() == Role.STOCK || user.getRole() == Role.FINANCE) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /**
     * 客户编辑/删除/跟进权限：ADMIN 全部、SALES 本人。
     */
    private void checkCustomerEditPermission(LoginUser user, Customer customer) {
        if (user.isAdmin()) {
            return;
        }
        if (user.getRole() == Role.SALES && customer.getSalesId().equals(user.getId())) {
            return;
        }
        throw new ForbiddenException(ResultCode.DATA_NOT_OWNED);
    }

    /** 归属人解析：SALES 强制本人；ADMIN 用传入值，空则本人 */
    private Long resolveSalesId(LoginUser user, Long formSalesId) {
        if (user.getRole() == Role.SALES) {
            return user.getId();
        }
        return formSalesId == null ? user.getId() : formSalesId;
    }

    /** 归属销售顾问存在性校验 */
    private void ensureEmployeeExists(Long salesId) {
        if (salesId == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "请选择归属销售顾问");
        }
        Employee employee = employeeMapper.selectById(salesId);
        if (employee == null) {
            throw new BizException(ResultCode.DATA_NOT_FOUND, "归属销售顾问不存在");
        }
    }

    /**
     * 手机号唯一性（同一销售名下，FR-3.8）。
     *
     * <p>唯一索引 {@code uk_customer_sales_phone (sales_id, phone, deleted)} 兜底，
     * 此处显式校验给出明确提示，不依赖撞索引转 500。</p>
     */
    private void ensurePhoneAvailable(String phone, Long salesId, Long excludeId) {
        Long count = baseMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getPhone, phone)
                .eq(Customer::getSalesId, salesId)
                .ne(excludeId != null, Customer::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.PHONE_DUPLICATED);
        }
    }

    /** 意向等级规范化：空默认 C，非法抛参数错误 */
    private String normalizeIntentLevel(String level) {
        if (level == null || level.isBlank()) {
            return IntentLevel.C.getCode();
        }
        IntentLevel intentLevel = IntentLevel.ofNullable(level);
        if (intentLevel == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的意向等级：" + level);
        }
        return intentLevel.getCode();
    }

    /** 客户来源解析：非法抛参数错误 */
    private CustomerSource resolveSource(Integer source) {
        CustomerSource result = CustomerSource.ofNullable(source);
        if (result == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的客户来源");
        }
        return result;
    }

    /** 跟进方式解析：非法抛参数错误 */
    private FollowWay resolveFollowWay(Integer followWay) {
        FollowWay result = FollowWay.ofNullable(followWay);
        if (result == null) {
            throw new BizException(ResultCode.PARAM_INVALID, "非法的跟进方式");
        }
        return result;
    }

    /** 客户 VO 枚举名称译码（gender/source/status/intentLevel → 中文名） */
    private void enrichCustomer(CustomerVO vo) {
        if (vo == null) {
            return;
        }
        Gender gender = Gender.ofNullable(vo.getGender());
        vo.setGenderName(gender == null ? null : gender.getDesc());
        CustomerSource source = CustomerSource.ofNullable(vo.getSource());
        vo.setSourceName(source == null ? null : source.getDesc());
        CustomerStatus status = CustomerStatus.ofNullable(vo.getStatus());
        vo.setStatusName(status == null ? null : status.getDesc());
        IntentLevel level = IntentLevel.ofNullable(vo.getIntentLevel());
        vo.setIntentLevelName(level == null ? null : level.getDesc());
    }

    /** 跟进 VO 枚举名称译码（followWay → 中文名） */
    private void enrichFollow(FollowRecordVO vo) {
        if (vo == null) {
            return;
        }
        FollowWay way = FollowWay.ofNullable(vo.getFollowWay());
        vo.setFollowWayName(way == null ? null : way.getDesc());
    }

    /** 跟进实体转 VO（带跟进人姓名） */
    private FollowRecordVO toFollowRecordVO(FollowRecord record, String salesName) {
        FollowRecordVO vo = new FollowRecordVO();
        vo.setId(record.getId());
        vo.setCustomerId(record.getCustomerId());
        vo.setSalesId(record.getSalesId());
        vo.setSalesName(salesName);
        FollowWay way = record.getFollowWay();
        vo.setFollowWay(way == null ? null : way.getCode());
        vo.setFollowWayName(way == null ? null : way.getDesc());
        vo.setContent(record.getContent());
        vo.setFollowTime(record.getFollowTime());
        vo.setNextFollowTime(record.getNextFollowTime());
        vo.setCreateTime(record.getCreateTime());
        return vo;
    }
}
