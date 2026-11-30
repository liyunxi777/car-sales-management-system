package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.converter.EmployeeConverter;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.ResultCode;
import com.carsales.common.util.JwtUtil;
import com.carsales.common.util.PasswordUtil;
import com.carsales.config.AppProperties;
import com.carsales.dto.ChangePasswordForm;
import com.carsales.dto.LoginForm;
import com.carsales.entity.Employee;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.service.AuthService;
import com.carsales.service.EmployeeService;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.LoginVO;
import com.carsales.vo.TokenVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 认证服务实现（需求 5.1，契约见 docs/api/01-认证登录-接口契约.md）。
 *
 * <p>登录安全（FR-1.3 / CLAUDE.md 2.6）：连续 5 次失败锁定 10 分钟，
 * 阈值与时长由 {@code app.security.*} 配置注入，不写死。</p>
 */
@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    private final EmployeeMapper employeeMapper;
    private final EmployeeService employeeService;
    private final PasswordUtil passwordUtil;
    private final JwtUtil jwtUtil;
    private final AppProperties appProperties;

    public AuthServiceImpl(EmployeeMapper employeeMapper,
                           EmployeeService employeeService,
                           PasswordUtil passwordUtil,
                           JwtUtil jwtUtil,
                           AppProperties appProperties) {
        this.employeeMapper = employeeMapper;
        this.employeeService = employeeService;
        this.passwordUtil = passwordUtil;
        this.jwtUtil = jwtUtil;
        this.appProperties = appProperties;
    }

    /**
     * 登录。
     *
     * <p><b>刻意不加 {@code @Transactional}</b>：失败计数递增与锁定时间必须在抛出
     * 业务异常后<b>仍然生效</b>。若包在事务里，抛 1004/1006 会触发回滚，
     * 计数永远停在 0，连续失败锁定（FR-1.3）形同虚设、爆破防护失效。
     * 本方法每次只执行一条 UPDATE，无跨语句原子性需求，依赖单语句自动提交即可。</p>
     */
    @Override
    public LoginVO login(LoginForm form) {
        String account = form.getAccount().trim();
        Employee employee = employeeMapper.selectOne(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getAccount, account));

        // 账号不存在与密码错误返回同一码，避免攻击者借响应差异枚举有效账号
        if (employee == null) {
            log.warn("登录失败：账号不存在, account={}", account);
            throw new BizException(ResultCode.LOGIN_FAILED);
        }

        if (employee.getStatus() == EmployeeStatus.DISABLED) {
            log.warn("登录失败：账号已停用, employeeId={}, account={}", employee.getId(), account);
            throw new BizException(ResultCode.ACCOUNT_DISABLED);
        }

        // 锁定中：按剩余时间提示，不再校验密码（锁定期内即使输对也拒绝）
        LocalDateTime now = LocalDateTime.now();
        if (employee.getLockUntil() != null && employee.getLockUntil().isAfter(now)) {
            long remainMinutes = Math.max(1L,
                    Duration.between(now, employee.getLockUntil()).toMinutes() + 1);
            log.warn("登录失败：账号锁定中, employeeId={}, 剩余约 {} 分钟", employee.getId(), remainMinutes);
            throw new BizException(ResultCode.ACCOUNT_LOCKED, remainMinutes);
        }

        if (!passwordUtil.matches(form.getPassword(), employee.getPassword())) {
            handleLoginFailure(employee, now);
        }

        // 密码正确：清零失败计数、解除锁定、记录登录时间
        employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, employee.getId())
                .set(Employee::getLoginFailCount, 0)
                .set(Employee::getLockUntil, null)
                .set(Employee::getLastLoginTime, now));

        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generateToken(employee.getId(), employee.getRole(), employee.getTokenVersion()));
        vo.setTokenExpireSeconds(appProperties.getJwt().getExpireSeconds());
        vo.setEmployee(EmployeeConverter.toVO(employee));
        log.info("登录成功：employeeId={}, account={}, role={}",
                employee.getId(), account, employee.getRole());
        return vo;
    }

    /**
     * 处理一次密码错误：原子自增失败计数，达阈值则锁定。
     *
     * <p>用 {@code login_fail_count = login_fail_count + 1} 而非「先读后写」，
     * 避免并发尝试下的计数丢失（CLAUDE.md 3.2 同理：禁止两段式写法）。</p>
     */
    private void handleLoginFailure(Employee employee, LocalDateTime now) {
        AppProperties.Security security = appProperties.getSecurity();
        int maxFail = security.getMaxLoginFailCount();
        int currentFail = employee.getLoginFailCount() == null ? 0 : employee.getLoginFailCount();

        if (currentFail + 1 >= maxFail) {
            // 达到阈值：写入锁定截止时间并把计数归零，解锁后重新从 0 计数
            LocalDateTime lockUntil = now.plusMinutes(security.getLockMinutes());
            employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                    .eq(Employee::getId, employee.getId())
                    .set(Employee::getLoginFailCount, 0)
                    .set(Employee::getLockUntil, lockUntil));
            log.warn("登录失败：已达 {} 次，账号锁定至 {}, employeeId={}",
                    maxFail, lockUntil, employee.getId());
            throw new BizException(ResultCode.ACCOUNT_LOCKED, security.getLockMinutes());
        }

        employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, employee.getId())
                .setSql("login_fail_count = login_fail_count + 1"));
        log.warn("登录失败：密码错误, employeeId={}, 累计失败 {} 次", employee.getId(), currentFail + 1);
        throw new BizException(ResultCode.LOGIN_FAILED);
    }

    @Override
    public EmployeeVO getCurrentUser(Long employeeId) {
        Employee employee = employeeService.getByIdIgnoreStatus(employeeId);
        if (employee == null) {
            throw new BizException(ResultCode.EMPLOYEE_NOT_FOUND);
        }
        // 不校验 must_change_pwd：前端需要拿到该标记才能把用户引导去改密，
        // 若在此抛 1009 会导致前端反复被拦、无法进入改密页（见契约「强制改密拦截」）
        return EmployeeConverter.toVO(employee);
    }

    /**
     * 修改本人密码（FR-1.5）。成功后 token_version+1，旧 token 全部失效。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long employeeId, ChangePasswordForm form) {
        Employee employee = employeeService.getByIdIgnoreStatus(employeeId);
        if (employee == null) {
            throw new BizException(ResultCode.EMPLOYEE_NOT_FOUND);
        }
        if (!passwordUtil.matches(form.getOldPassword(), employee.getPassword())) {
            throw new BizException(ResultCode.OLD_PASSWORD_ERROR);
        }
        if (passwordUtil.matches(form.getNewPassword(), employee.getPassword())) {
            throw new BizException(ResultCode.PASSWORD_SAME_AS_OLD);
        }

        // 单条 UPDATE 完成改密的全部字段变更：
        // 1) token_version+1 使已签发 token 立即失效（CLAUDE.md 2.6）；
        // 2) must_change_pwd 置 0，解除强制改密拦截；
        // 3) 失败计数与锁定一并清零——密码已改，历史失败不再有意义。
        // 不拆成多条 UPDATE：同一事务内重复写同一行既浪费，也可能与乐观锁互相干扰。
        int newVersion = (employee.getTokenVersion() == null ? 0 : employee.getTokenVersion()) + 1;
        employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, employeeId)
                .set(Employee::getPassword, passwordUtil.encode(form.getNewPassword()))
                .set(Employee::getMustChangePwd, 0)
                .set(Employee::getPwdUpdateTime, LocalDateTime.now())
                .set(Employee::getLoginFailCount, 0)
                .set(Employee::getLockUntil, null)
                .set(Employee::getTokenVersion, newVersion));

        log.info("密码修改成功：employeeId={}, tokenVersion -> {}", employeeId, newVersion);
    }

    @Override
    public TokenVO refreshToken(Long employeeId) {
        Employee employee = employeeService.getByIdIgnoreStatus(employeeId);
        if (employee == null) {
            throw new BizException(ResultCode.EMPLOYEE_NOT_FOUND);
        }
        // 续签等同于一次身份校验：停用账号不得续期
        if (employee.getStatus() == EmployeeStatus.DISABLED) {
            throw new BizException(ResultCode.ACCOUNT_DISABLED);
        }
        TokenVO vo = new TokenVO();
        vo.setToken(jwtUtil.generateToken(employee.getId(), employee.getRole(), employee.getTokenVersion()));
        vo.setTokenExpireSeconds(appProperties.getJwt().getExpireSeconds());
        return vo;
    }

    @Override
    public void logout(Long employeeId) {
        LoginUser user = UserContext.get();
        // 只做留痕，不动 token_version，避免把同账号其他终端踢下线（见接口契约与 FR-11.2）
        log.info("退出登录：employeeId={}, account={}", employeeId,
                user == null ? null : user.getAccount());
    }

    // Entity → VO 统一由 EmployeeConverter 完成：认证模块与员工管理模块共用同一转换，
    // 避免新增字段时只改一处导致另一个模块静默返回 null（见 EmployeeConverter 类注释）
}
