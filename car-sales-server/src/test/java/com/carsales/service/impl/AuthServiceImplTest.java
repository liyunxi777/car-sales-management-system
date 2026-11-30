package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.ResultCode;
import com.carsales.common.util.PasswordUtil;
import com.carsales.common.util.JwtUtil;
import com.carsales.config.AppProperties;
import com.carsales.dto.ChangePasswordForm;
import com.carsales.dto.LoginForm;
import com.carsales.entity.Employee;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.service.EmployeeService;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.LoginVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录与改密的安全逻辑测试（需求 FR-1.1 / FR-1.3 / FR-1.5，CLAUDE.md 2.6、2.9）。
 *
 * <p>重点覆盖会被绕过就会出安全问题的分支：</p>
 * <ul>
 *   <li>账号不存在与密码错误返回<b>同一</b>业务码，不泄露账号是否存在；</li>
 *   <li>连续失败达阈值后锁定，且锁定期内即使密码正确也拒绝；</li>
 *   <li>停用账号不得登录、不得续签；</li>
 *   <li>改密必须验原密码、拒绝新旧相同、成功后 token_version+1 使旧 token 失效。</li>
 * </ul>
 *
 * <p>{@code PasswordUtil} 与 {@code JwtUtil} 用真实实现（不 mock）：本测试要验证的正是
 * 「BCrypt 比对」与「token 确实签出来了」，mock 掉会失去意义。</p>
 */
@ExtendWith(MockitoExtension.class)
// 多个用例复用同一套 employee 桩，部分用例不会触达所有桩方法，故放宽严格度
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceImplTest {

    private static final String PASSWORD = "Admin@123";

    @Mock
    private EmployeeMapper employeeMapper;

    @Mock
    private EmployeeService employeeService;

    private AuthServiceImpl authService;
    private AppProperties appProperties;

    /**
     * 初始化 MyBatis-Plus 的 TableInfo。
     *
     * <p>纯 Mockito 单测没有 Spring 上下文，{@code LambdaQueryWrapper.eq(Employee::getXxx, ...)}
     * 在解析列名时要求实体已注册 TableInfo，否则抛「can not find lambda cache」。
     * 这里手动注册一次，避免为了测试而引入 {@code @SpringBootTest} 与数据库依赖。</p>
     */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), Employee.class);
    }

    @BeforeEach
    void setUp() {
        appProperties = new AppProperties();
        PasswordUtil passwordUtil = new PasswordUtil(appProperties);
        JwtUtil jwtUtil = new JwtUtil(appProperties);
        authService = new AuthServiceImpl(
                employeeMapper, employeeService, passwordUtil, jwtUtil, appProperties);
    }

    /** 构造一个在职、未锁定、密码为 {@link #PASSWORD} 的员工 */
    private Employee activeEmployee() {
        Employee employee = new Employee();
        employee.setId(1L);
        employee.setName("系统管理员");
        employee.setAccount("admin");
        employee.setPassword(new PasswordUtil(appProperties).encode(PASSWORD));
        employee.setRole(Role.ADMIN);
        employee.setPhone("13800000000");
        employee.setStatus(EmployeeStatus.ON_JOB);
        employee.setMustChangePwd(0);
        employee.setLoginFailCount(0);
        employee.setTokenVersion(0);
        return employee;
    }

    private LoginForm loginForm(String password) {
        LoginForm form = new LoginForm();
        form.setAccount("admin");
        form.setPassword(password);
        return form;
    }

    // ------------------------------------------------------------------
    // 登录：成功路径
    // ------------------------------------------------------------------

    @Test
    @DisplayName("登录成功：签发 token 并清零失败计数")
    void loginSuccessIssuesToken() {
        when(employeeMapper.selectOne(any())).thenReturn(activeEmployee());

        LoginVO vo = authService.login(loginForm(PASSWORD));

        Assertions.assertNotNull(vo.getToken(), "必须签发 token");
        Assertions.assertEquals(appProperties.getJwt().getExpireSeconds(), vo.getTokenExpireSeconds(),
                "有效期须与后端配置一致，前端据此安排续签节流");
        Assertions.assertNotNull(vo.getEmployee());
        Assertions.assertEquals("admin", vo.getEmployee().getAccount());
        Assertions.assertEquals(Role.ADMIN.getCode(), vo.getEmployee().getRole());

        // 成功后必须写库清零失败计数与锁定时间
        verify(employeeMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("登录返回的 EmployeeVO 不得包含密码等安全字段")
    void loginVoNeverLeaksPassword() {
        when(employeeMapper.selectOne(any())).thenReturn(activeEmployee());

        EmployeeVO vo = authService.login(loginForm(PASSWORD)).getEmployee();

        // VO 上根本没有 password / tokenVersion / lockUntil / loginFailCount 字段，
        // 这里通过反射确认字段未被后续维护误加回去
        for (java.lang.reflect.Field field : EmployeeVO.class.getDeclaredFields()) {
            String name = field.getName().toLowerCase();
            Assertions.assertFalse(name.contains("password"), "EmployeeVO 不得暴露 password");
            Assertions.assertFalse(name.contains("tokenversion"), "EmployeeVO 不得暴露 tokenVersion");
            Assertions.assertFalse(name.contains("lockuntil"), "EmployeeVO 不得暴露 lockUntil");
            Assertions.assertFalse(name.contains("failcount"), "EmployeeVO 不得暴露 loginFailCount");
        }
        Assertions.assertNotNull(vo.getMustChangePwd(), "mustChangePwd 需下发，前端据此引导改密");
    }

    @Test
    @DisplayName("首次登录：mustChangePwd=true 仍正常签发 token")
    void loginAllowsMustChangePwd() {
        Employee employee = activeEmployee();
        employee.setMustChangePwd(1);
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        LoginVO vo = authService.login(loginForm(PASSWORD));

        Assertions.assertNotNull(vo.getToken(), "强制改密不应阻止登录，否则用户无法进入改密页");
        Assertions.assertTrue(vo.getEmployee().getMustChangePwd());
    }

    // ------------------------------------------------------------------
    // 登录：失败与锁定（FR-1.3）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("账号不存在：返回 1004，不暴露账号是否存在")
    void loginUnknownAccountReturnsSameCode() {
        when(employeeMapper.selectOne(any())).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.login(loginForm(PASSWORD)));

        Assertions.assertEquals(ResultCode.LOGIN_FAILED.getCode(), e.getCode(),
                "账号不存在必须与密码错误同码，否则可被用于枚举有效账号");
        verify(employeeMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("密码错误（未达阈值）：返回 1004 并写库累加失败计数")
    void loginWrongPasswordIncrementsFailCount() {
        Employee employee = activeEmployee();
        employee.setLoginFailCount(2);
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.login(loginForm("wrong-password")));

        Assertions.assertEquals(ResultCode.LOGIN_FAILED.getCode(), e.getCode());
        // 计数必须落库，否则重启后计数丢失、爆破防护失效
        verify(employeeMapper, times(1)).update(isNull(), any());
    }

    @Test
    @DisplayName("第 5 次密码错误：锁定账号并返回 1006")
    void loginLocksAccountAtThreshold() {
        Employee employee = activeEmployee();
        // 已失败 4 次，本次是第 5 次 → 达 app.security.max-login-fail-count
        employee.setLoginFailCount(appProperties.getSecurity().getMaxLoginFailCount() - 1);
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.login(loginForm("wrong-password")));

        Assertions.assertEquals(ResultCode.ACCOUNT_LOCKED.getCode(), e.getCode());
        Assertions.assertTrue(e.getMessage().contains(
                        String.valueOf(appProperties.getSecurity().getLockMinutes())),
                "提示须含锁定时长，实际：" + e.getMessage());
        verify(employeeMapper, times(1)).update(isNull(), any());
    }

    @Test
    @DisplayName("锁定期间即使密码正确也拒绝，且不再校验密码")
    void loginRejectsCorrectPasswordWhileLocked() {
        Employee employee = activeEmployee();
        employee.setLockUntil(LocalDateTime.now().plusMinutes(5));
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.login(loginForm(PASSWORD)));

        Assertions.assertEquals(ResultCode.ACCOUNT_LOCKED.getCode(), e.getCode());
        // 锁定期内不应清零计数/更新时间，即不执行成功路径的写库
        verify(employeeMapper, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("锁定期已过：可重新校验密码")
    void loginAllowsRetryAfterLockExpired() {
        Employee employee = activeEmployee();
        employee.setLockUntil(LocalDateTime.now().minusMinutes(1));
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        LoginVO vo = authService.login(loginForm(PASSWORD));

        Assertions.assertNotNull(vo.getToken());
    }

    @Test
    @DisplayName("停用账号：返回 1005")
    void loginRejectsDisabledAccount() {
        Employee employee = activeEmployee();
        employee.setStatus(EmployeeStatus.DISABLED);
        when(employeeMapper.selectOne(any())).thenReturn(employee);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.login(loginForm(PASSWORD)));

        Assertions.assertEquals(ResultCode.ACCOUNT_DISABLED.getCode(), e.getCode());
    }

    // ------------------------------------------------------------------
    // 修改密码（FR-1.5）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("改密：原密码错误返回 1007，且不更新任何字段")
    void changePasswordRejectsWrongOldPassword() {
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(activeEmployee());
        ChangePasswordForm form = new ChangePasswordForm();
        form.setOldPassword("wrong-old");
        form.setNewPassword("NewPass@123");

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.changePassword(1L, form));

        Assertions.assertEquals(ResultCode.OLD_PASSWORD_ERROR.getCode(), e.getCode());
        verify(employeeMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("改密：新旧密码相同返回 1008")
    void changePasswordRejectsSamePassword() {
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(activeEmployee());
        ChangePasswordForm form = new ChangePasswordForm();
        form.setOldPassword(PASSWORD);
        form.setNewPassword(PASSWORD);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.changePassword(1L, form));

        Assertions.assertEquals(ResultCode.PASSWORD_SAME_AS_OLD.getCode(), e.getCode());
        verify(employeeMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("改密成功：单条 UPDATE 完成改密并使旧 token 失效")
    @SuppressWarnings("unchecked") // ArgumentCaptor 捕获泛型 Wrapper 的固有 unchecked，仅此一处
    void changePasswordBumpsTokenVersion() {
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(activeEmployee());
        ChangePasswordForm form = new ChangePasswordForm();
        form.setOldPassword(PASSWORD);
        form.setNewPassword("NewPass@123");

        Assertions.assertDoesNotThrow(() -> authService.changePassword(1L, form));

        // 只允许一次写库：密码、must_change_pwd、token_version、失败计数须在同一条 UPDATE 内完成，
        // 拆成多条会对同一行重复写入（见 AuthServiceImpl#changePassword 注释）
        ArgumentCaptor<LambdaUpdateWrapper<Employee>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(employeeMapper, times(1)).update(isNull(), captor.capture());

        // 直接断言生成的 SET 子句，比「数调用次数」更能防止字段被漏改
        String sqlSet = captor.getValue().getSqlSet();
        Assertions.assertTrue(sqlSet.contains("token_version"),
                "改密必须递增 token_version，否则旧 token 不会失效。实际 SET：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("password"), "SET 须包含 password：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("must_change_pwd"),
                "SET 须解除强制改密标记：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("login_fail_count"),
                "SET 须清零失败计数：" + sqlSet);
    }

    @Test
    @DisplayName("改密：员工不存在返回 1010")
    void changePasswordRejectsUnknownEmployee() {
        when(employeeService.getByIdIgnoreStatus(99L)).thenReturn(null);
        ChangePasswordForm form = new ChangePasswordForm();
        form.setOldPassword(PASSWORD);
        form.setNewPassword("NewPass@123");

        BizException e = Assertions.assertThrows(BizException.class,
                () -> authService.changePassword(99L, form));

        Assertions.assertEquals(ResultCode.EMPLOYEE_NOT_FOUND.getCode(), e.getCode());
    }

    // ------------------------------------------------------------------
    // 续签与当前用户
    // ------------------------------------------------------------------

    @Test
    @DisplayName("续签：停用账号不得续期")
    void refreshRejectsDisabledAccount() {
        Employee employee = activeEmployee();
        employee.setStatus(EmployeeStatus.DISABLED);
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(employee);

        BizException e = Assertions.assertThrows(BizException.class, () -> authService.refreshToken(1L));

        Assertions.assertEquals(ResultCode.ACCOUNT_DISABLED.getCode(), e.getCode(),
                "续签等同一次身份校验，停用账号必须拒绝，否则停用不生效");
    }

    @Test
    @DisplayName("续签：在职账号签发新 token")
    void refreshIssuesNewToken() {
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(activeEmployee());

        Assertions.assertNotNull(authService.refreshToken(1L).getToken());
    }

    @Test
    @DisplayName("current-user：强制改密期间也须返回员工信息")
    void currentUserReturnsInfoEvenWhenMustChangePwd() {
        Employee employee = activeEmployee();
        employee.setMustChangePwd(1);
        when(employeeService.getByIdIgnoreStatus(1L)).thenReturn(employee);

        EmployeeVO vo = authService.getCurrentUser(1L);

        // 若此处抛 1009，前端将拿不到 mustChangePwd 标记，无法引导改密而陷入死循环
        Assertions.assertTrue(vo.getMustChangePwd());
        Assertions.assertEquals("admin", vo.getAccount());
    }
}
