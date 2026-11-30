package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.carsales.common.context.UserContext;
import com.carsales.common.converter.EmployeeConverter;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.common.util.PasswordUtil;
import com.carsales.config.AppProperties;
import com.carsales.dto.EmployeeForm;
import com.carsales.dto.EmployeePatchForm;
import com.carsales.dto.EmployeeQuery;
import com.carsales.entity.Employee;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.service.EmployeeService;
import com.carsales.vo.EmployeeCreateVO;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.ResetPasswordVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工服务实现（需求 5.9，FR-9.1 ~ FR-9.3）。
 *
 * <p>契约见 {@code docs/api/03-员工管理-接口契约.md}。</p>
 *
 * <p><b>不提供删除方法</b>：FR-9.2 与 CLAUDE.md 3.5 明确「员工离职置停用，禁止删除账号」，
 * 历史订单/客户/合同的归属人依赖员工 ID，删除会造成审计断裂。</p>
 */
@Slf4j
@Service
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements EmployeeService {

    private final PasswordUtil passwordUtil;
    private final AppProperties appProperties;

    public EmployeeServiceImpl(PasswordUtil passwordUtil, AppProperties appProperties) {
        this.passwordUtil = passwordUtil;
        this.appProperties = appProperties;
    }

    @Override
    public Employee getByIdIgnoreStatus(Long id) {
        if (id == null) {
            return null;
        }
        return this.getById(id);
    }

    @Override
    public PageResult<EmployeeVO> pageQuery(EmployeeQuery query) {
        // 角色过滤：非法角色编码直接返回空页，而不是抛错——查询场景下「查不到」比「报错」更合理，
        // 且避免前端下拉与后端枚举短暂不一致时整页不可用
        Role role = query.resolveRole();
        if (StringUtils.hasText(query.getRole()) && role == null) {
            log.warn("员工查询：非法角色编码 role={}，返回空结果", query.getRole());
            return PageResult.empty(query.getPageNum(), query.getPageSize());
        }

        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<Employee>()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Employee::getName, query.getKeyword()).or()
                        .like(Employee::getAccount, query.getKeyword()))
                .eq(role != null, Employee::getRole, role)
                .eq(query.getStatus() != null, Employee::getStatus,
                        query.getStatus() == null ? null : EmployeeStatus.ofNullable(query.getStatus()))
                // 新建的排前面，便于管理员确认刚录入的账号
                .orderByDesc(Employee::getCreateTime)
                .orderByDesc(Employee::getId);

        Page<Employee> page = this.page(
                Page.of(query.getPageNum(), query.getPageSize()), wrapper);

        List<EmployeeVO> records = page.getRecords().stream()
                .map(EmployeeConverter::toVO)
                .collect(Collectors.toList());
        return PageResult.of(page.getTotal(), records, page.getCurrent(), page.getSize());
    }

    @Override
    public EmployeeVO getDetail(Long id) {
        return EmployeeConverter.toVO(requireEmployee(id));
    }

    /**
     * 新增员工。
     *
     * <p>密码、状态、安全计数一律由服务端写入，不接受前端传值：
     * 否则调用方可构造 {@code must_change_pwd=0} 绕过首次改密，或直接传入弱口令。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeCreateVO create(EmployeeForm form) {
        Role role = resolveRoleOrThrow(form.getRole());
        String account = form.getAccount().trim();

        // 账号唯一性显式校验（CLAUDE.md 2.4：业务级唯一性在 Service 做）。
        // 不依赖唯一索引兜底：撞索引会抛出 SQLException 被全局处理器转成 500「系统繁忙」，
        // 用户看不到「账号已存在」这样的明确提示。
        ensureAccountAvailable(account);

        String initialPassword = appProperties.getSecurity().getInitialPassword();
        Employee employee = new Employee();
        employee.setName(form.getName().trim());
        employee.setAccount(account);
        employee.setPassword(passwordUtil.encode(initialPassword));
        employee.setRole(role);
        employee.setPhone(form.getPhone());
        employee.setRemark(form.getRemark());
        // 服务端固定写入的初始安全状态
        employee.setStatus(EmployeeStatus.ON_JOB);
        employee.setMustChangePwd(1);
        employee.setLoginFailCount(0);
        employee.setTokenVersion(0);
        employee.setLockUntil(null);
        employee.setPwdUpdateTime(LocalDateTime.now());

        this.save(employee);
        log.info("新增员工：employeeId={}, account={}, role={}, 操作人={}",
                employee.getId(), account, role, UserContext.getUserId());

        EmployeeCreateVO vo = new EmployeeCreateVO();
        vo.setEmployee(EmployeeConverter.toVO(employee));
        // 初始密码明文仅本次响应返回，前端不得持久化
        vo.setInitialPassword(initialPassword);
        return vo;
    }

    /**
     * 全量修改基本资料。
     *
     * <p>{@code account} 刻意不更新：账号是登录凭证与历史数据关联键，
     * 改动会让既有订单/客户的归属人追溯断裂。{@code role}/{@code status} 走 PATCH。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeVO updateProfile(Long id, EmployeeForm form) {
        // 先校验角色编码再查库（与 patch 保持同一校验顺序）：
        // 表单里带 role 只是为了复用同一个 Form，真正的调岗必须走 PATCH；
        // 此处校验合法性但不落库，避免整表提交时误改权限
        resolveRoleOrThrow(form.getRole());

        Employee employee = requireEmployee(id);

        employee.setName(form.getName().trim());
        employee.setPhone(form.getPhone());
        employee.setRemark(form.getRemark());
        this.updateById(employee);

        log.info("修改员工资料：employeeId={}, account={}, 操作人={}",
                id, employee.getAccount(), UserContext.getUserId());
        return EmployeeConverter.toVO(requireEmployee(id));
    }

    /**
     * 部分修改状态与角色（FR-9.2 / FR-9.3）。
     *
     * <p>事务内先对在职管理员行加锁（{@code countActiveAdminsForUpdate}）再做保护校验，
     * 使「两名管理员互相停用」的并发场景串行化，避免双双通过校验导致系统零管理员。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeVO patch(Long id, EmployeePatchForm form) {
        // 校验顺序刻意安排为「参数 → 自身 → 资源 → 业务保护」：
        // 前两步都不查库，非法参数（如角色编码写错）应在打库之前就被拒，
        // 否则既浪费一次查询，错误码也会被资源不存在掩盖（返回 1010 而非 2003）
        if (form.isEmpty()) {
            throw new BizException(ResultCode.PARAM_INVALID, "请至少提供状态或角色中的一项修改");
        }

        Role targetRole = form.getRole() == null || form.getRole().isBlank()
                ? null : resolveRoleOrThrow(form.getRole());
        EmployeeStatus targetStatus = form.getStatus() == null
                ? null : EmployeeStatus.ofNullable(form.getStatus());
        if (targetStatus == null && form.getStatus() != null) {
            throw new BizException(ResultCode.PARAM_INVALID, "状态只能为 0（停用）或 1（在职）");
        }

        // 不得操作当前登录账号自己：管理员把自己停用或调岗后会立刻失去后台权限，
        // 且这是误操作的常见来源
        Long currentUserId = UserContext.requireUserId();
        if (currentUserId.equals(id)) {
            throw new BizException(ResultCode.SELF_OPERATION_DENIED);
        }

        Employee employee = requireEmployee(id);

        // 锁住在职管理员集合后再判断：若本次操作会让目标员工不再是「在职 ADMIN」，
        // 且他是最后一名，则拒绝
        boolean losingAdmin = employee.getRole() == Role.ADMIN
                && employee.getStatus() == EmployeeStatus.ON_JOB
                && (isDisabling(targetStatus, employee.getStatus())
                    || isDemoting(targetRole, employee.getRole()));
        if (losingAdmin) {
            int activeAdmins = baseMapper.countActiveAdminsForUpdate();
            if (activeAdmins <= 1) {
                log.warn("拒绝停用/调岗最后一名在职管理员：targetEmployeeId={}, 操作人={}",
                        id, currentUserId);
                throw new BizException(ResultCode.LAST_ADMIN_PROTECTED);
            }
        }

        LambdaUpdateWrapper<Employee> update = new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, id);
        if (targetRole != null) {
            update.set(Employee::getRole, targetRole);
        }
        if (targetStatus != null) {
            update.set(Employee::getStatus, targetStatus);
        }
        this.update(update);

        // 不递增 token_version：AuthInterceptor 每次请求都从 DB 重载 role/status，
        // 调岗与停用在下一次请求即生效；递增版本会强制该员工立刻掉线，属于过度处理。
        // 前端菜单不会自动刷新（需用户刷新页面重拉 current-user），但服务端权限已即时收敛。
        log.info("修改员工状态/角色：employeeId={}, role {} -> {}, status {} -> {}, 操作人={}",
                id, employee.getRole(), targetRole == null ? employee.getRole() : targetRole,
                employee.getStatus(), targetStatus == null ? employee.getStatus() : targetStatus,
                currentUserId);

        return EmployeeConverter.toVO(requireEmployee(id));
    }

    /**
     * 重置密码为初始密码。
     *
     * <p>与「调岗不递增 token_version」相反，此处必须递增：改密属于凭证变更，
     * 旧 token 必须立即作废（CLAUDE.md 2.6）。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResetPasswordVO resetPassword(Long id) {
        Employee employee = requireEmployee(id);

        Long currentUserId = UserContext.requireUserId();
        if (currentUserId.equals(id)) {
            // 本人改密必须验原密码，走 /api/auth/change-password
            throw new BizException(ResultCode.SELF_OPERATION_DENIED,
                    "不允许重置自己的密码，请通过个人中心修改密码");
        }

        String initialPassword = appProperties.getSecurity().getInitialPassword();
        int newVersion = (employee.getTokenVersion() == null ? 0 : employee.getTokenVersion()) + 1;
        // 单条 UPDATE 完成重置：密码、强制改密标记、改密时间、token 版本、失败计数清零
        this.update(new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, id)
                .set(Employee::getPassword, passwordUtil.encode(initialPassword))
                .set(Employee::getMustChangePwd, 1)
                .set(Employee::getPwdUpdateTime, LocalDateTime.now())
                .set(Employee::getTokenVersion, newVersion)
                .set(Employee::getLoginFailCount, 0)
                .set(Employee::getLockUntil, null));

        log.info("重置员工密码：employeeId={}, account={}, tokenVersion -> {}, 操作人={}",
                id, employee.getAccount(), newVersion, currentUserId);

        ResetPasswordVO vo = new ResetPasswordVO();
        vo.setInitialPassword(initialPassword);
        return vo;
    }

    // ------------------------------------------------------------------
    // 内部辅助
    // ------------------------------------------------------------------

    /** 取员工，不存在抛 1010 */
    private Employee requireEmployee(Long id) {
        Employee employee = this.getById(id);
        if (employee == null) {
            throw new BizException(ResultCode.EMPLOYEE_NOT_FOUND);
        }
        return employee;
    }

    /** 解析角色编码，非法抛 2003 */
    private Role resolveRoleOrThrow(String roleCode) {
        Role role = Role.of(roleCode);
        if (role == null) {
            throw new BizException(ResultCode.ROLE_NOT_ALLOWED,
                    "非法的角色编码：" + roleCode);
        }
        return role;
    }

    /**
     * 账号可用性校验。
     *
     * <p>唯一索引为 {@code uk_employee_account (account, deleted)}，
     * 因此「同账号已有一条 deleted=1 的历史行」不会与新增冲突（新行 deleted=0），
     * 属正常放行；只有已存在 deleted=0 的行才拒绝。此处显式区分，
     * 不依赖数据库异常兜底（撞索引会被转成 500，用户看不到明确提示）。</p>
     */
    private void ensureAccountAvailable(String account) {
        Long exists = baseMapper.selectCount(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getAccount, account));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.ACCOUNT_DUPLICATED);
        }
    }

    /** 本次是否把在职员工置为停用 */
    private boolean isDisabling(EmployeeStatus targetStatus, EmployeeStatus current) {
        return targetStatus == EmployeeStatus.DISABLED && current == EmployeeStatus.ON_JOB;
    }

    /** 本次是否把 ADMIN 调成其他角色 */
    private boolean isDemoting(Role targetRole, Role current) {
        return targetRole != null && targetRole != Role.ADMIN && current == Role.ADMIN;
    }
}
