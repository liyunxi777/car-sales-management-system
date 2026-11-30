package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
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
import com.carsales.vo.EmployeeCreateVO;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.ResetPasswordVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 员工管理测试（需求 5.9，FR-9.1 ~ FR-9.3；契约 docs/api/03-员工管理-接口契约.md）。
 *
 * <p>重点覆盖本轮新增的<b>管理员保护规则</b>——这两条是需求文档未覆盖、经确认采纳的安全约束，
 * 一旦失效会导致系统失去唯一后台入口，必须有测试守住：</p>
 * <ul>
 *   <li>1012 不得对当前登录账号自己停用/调岗/重置密码；</li>
 *   <li>1011 不得使系统失去最后一名在职 ADMIN。</li>
 * </ul>
 *
 * <p>另覆盖新增员工时的服务端强制字段（初始密码 + 强制改密标记），
 * 防止后续改动让 {@code must_change_pwd} 被前端传值绕过。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmployeeServiceImplTest {

    /** 当前操作人（管理员）ID，与受测员工 ID 区分开 */
    private static final Long OPERATOR_ID = 99L;

    /** 受测员工 ID */
    private static final Long TARGET_ID = 1L;

    private static final String INITIAL_PASSWORD = "Car@123456";

    @Mock
    private EmployeeMapper employeeMapper;

    private EmployeeServiceImpl employeeService;
    private AppProperties appProperties;
    private PasswordUtil passwordUtil;

    /** 初始化 MyBatis-Plus TableInfo，使 Lambda Wrapper 能解析列名（纯单测无 Spring 上下文） */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), Employee.class);
    }

    @BeforeEach
    void setUp() {
        appProperties = new AppProperties();
        appProperties.getSecurity().setInitialPassword(INITIAL_PASSWORD);
        passwordUtil = new PasswordUtil(appProperties);
        employeeService = new EmployeeServiceImpl(passwordUtil, appProperties);
        // baseMapper 是 ServiceImpl 父类的 @Autowired 字段，单测中反射注入 mock
        ReflectionTestUtils.setField(employeeService, "baseMapper", employeeMapper);

        // 多数用例会走「当前登录人」判断，统一放入 UserContext
        UserContext.set(new LoginUser(OPERATOR_ID, "操作管理员", "admin2", Role.ADMIN));
    }

    @AfterEach
    void tearDown() {
        // ThreadLocal 必须清理，否则污染同 JVM 内的其他测试（CLAUDE.md 2.6）
        UserContext.clear();
    }

    // ------------------------------------------------------------------
    // 测试数据
    // ------------------------------------------------------------------

    private Employee employee(Long id, String account, Role role, EmployeeStatus status) {
        Employee e = new Employee();
        e.setId(id);
        e.setName("测试员工" + id);
        e.setAccount(account);
        e.setPassword(passwordUtil.encode(INITIAL_PASSWORD));
        e.setRole(role);
        e.setPhone("13800000001");
        e.setStatus(status);
        e.setMustChangePwd(0);
        e.setLoginFailCount(0);
        e.setTokenVersion(3);
        e.setLockUntil(null);
        e.setCreateTime(LocalDateTime.now());
        return e;
    }

    private Employee activeAdmin() {
        return employee(TARGET_ID, "admin", Role.ADMIN, EmployeeStatus.ON_JOB);
    }

    private EmployeeForm validForm() {
        EmployeeForm form = new EmployeeForm();
        form.setName("张三");
        form.setAccount("zhangsan");
        form.setRole(Role.SALES.getCode());
        form.setPhone("13900000001");
        form.setRemark("新入职销售");
        return form;
    }

    // ------------------------------------------------------------------
    // 新增员工（FR-9.1）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("新增员工：服务端强制写入初始密码与强制改密标记")
    void createSetsServerControlledSecurityFields() {
        when(employeeMapper.selectCount(any())).thenReturn(0L);
        when(employeeMapper.insert(any(Employee.class))).thenAnswer(invocation -> {
            Employee saved = invocation.getArgument(0);
            saved.setId(100L);
            return 1;
        });

        EmployeeCreateVO vo = employeeService.create(validForm());

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeMapper).insert(captor.capture());
        Employee saved = captor.getValue();

        // 密码必须是 BCrypt 密文且能匹配初始密码，绝不能是明文
        Assertions.assertNotEquals(INITIAL_PASSWORD, saved.getPassword(), "密码不得明文入库");
        Assertions.assertTrue(saved.getPassword().startsWith("$2a$"), "须为 BCrypt 密文");
        Assertions.assertTrue(passwordUtil.matches(INITIAL_PASSWORD, saved.getPassword()));

        // 强制改密标记是 FR-9.1/FR-1.3 的关键，必须服务端写死为 1
        Assertions.assertEquals(1, saved.getMustChangePwd(), "新员工必须强制改密");
        Assertions.assertEquals(EmployeeStatus.ON_JOB, saved.getStatus());
        Assertions.assertEquals(Role.SALES, saved.getRole());
        Assertions.assertEquals(0, saved.getLoginFailCount());
        Assertions.assertEquals(0, saved.getTokenVersion());
        Assertions.assertNull(saved.getLockUntil());

        // 初始密码明文仅本次响应返回
        Assertions.assertEquals(INITIAL_PASSWORD, vo.getInitialPassword());
        Assertions.assertNotNull(vo.getEmployee());
        // VO 不得回传密码：EmployeeVO 上根本不应存在 password 字段，
        // 用反射断言而非 getField（后者字段缺失会抛异常而非返回 null）
        Assertions.assertTrue(
                java.util.Arrays.stream(EmployeeVO.class.getDeclaredFields())
                        .noneMatch(f -> f.getName().toLowerCase().contains("password")),
                "EmployeeVO 不得暴露 password 字段");
    }

    @Test
    @DisplayName("新增员工：账号已存在返回 3005")
    void createRejectsDuplicateAccount() {
        when(employeeMapper.selectCount(any())).thenReturn(1L);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.create(validForm()));

        Assertions.assertEquals(ResultCode.ACCOUNT_DUPLICATED.getCode(), e.getCode());
        verify(employeeMapper, never()).insert(any(Employee.class));
    }

    @Test
    @DisplayName("新增员工：非法角色编码返回 2003")
    void createRejectsInvalidRole() {
        EmployeeForm form = validForm();
        form.setRole("MANAGER");

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.create(form));

        Assertions.assertEquals(ResultCode.ROLE_NOT_ALLOWED.getCode(), e.getCode());
        Assertions.assertTrue(e.getMessage().contains("MANAGER"), "提示须含非法值，实际：" + e.getMessage());
    }

    // ------------------------------------------------------------------
    // 管理员保护：不得操作自己（1012）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("PATCH：不允许停用自己，返回 1012")
    void patchRejectsDisablingSelf() {
        // 受测员工就是当前操作人
        when(employeeMapper.selectById(OPERATOR_ID)).thenReturn(
                employee(OPERATOR_ID, "admin2", Role.ADMIN, EmployeeStatus.ON_JOB));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(OPERATOR_ID, form));

        Assertions.assertEquals(ResultCode.SELF_OPERATION_DENIED.getCode(), e.getCode());
        verify(employeeMapper, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("PATCH：不允许调走自己的角色，返回 1012")
    void patchRejectsChangingOwnRole() {
        when(employeeMapper.selectById(OPERATOR_ID)).thenReturn(
                employee(OPERATOR_ID, "admin2", Role.ADMIN, EmployeeStatus.ON_JOB));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setRole(Role.SALES.getCode());

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(OPERATOR_ID, form));

        Assertions.assertEquals(ResultCode.SELF_OPERATION_DENIED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("重置密码：不允许重置自己，返回 1012")
    void resetPasswordRejectsSelf() {
        when(employeeMapper.selectById(OPERATOR_ID)).thenReturn(
                employee(OPERATOR_ID, "admin2", Role.ADMIN, EmployeeStatus.ON_JOB));

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.resetPassword(OPERATOR_ID));

        Assertions.assertEquals(ResultCode.SELF_OPERATION_DENIED.getCode(), e.getCode());
        verify(employeeMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------------
    // 管理员保护：最后一名在职 ADMIN（1011）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("PATCH：停用最后一名在职管理员返回 1011")
    void patchRejectsDisablingLastAdmin() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(activeAdmin());
        // 全系统只有这一名在职 ADMIN
        when(employeeMapper.countActiveAdminsForUpdate()).thenReturn(1);
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(TARGET_ID, form));

        Assertions.assertEquals(ResultCode.LAST_ADMIN_PROTECTED.getCode(), e.getCode());
        // 必须走加锁统计，否则并发下两名管理员互相停用会双双通过
        verify(employeeMapper, times(1)).countActiveAdminsForUpdate();
        verify(employeeMapper, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("PATCH：调走最后一名在职管理员的角色返回 1011")
    void patchRejectsDemotingLastAdmin() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(activeAdmin());
        when(employeeMapper.countActiveAdminsForUpdate()).thenReturn(1);
        EmployeePatchForm form = new EmployeePatchForm();
        form.setRole(Role.SALES.getCode());

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(TARGET_ID, form));

        Assertions.assertEquals(ResultCode.LAST_ADMIN_PROTECTED.getCode(), e.getCode());
        verify(employeeMapper, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("PATCH：还有第二名在职管理员时，停用其一放行")
    void patchAllowsDisablingWhenOtherAdminExists() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(activeAdmin());
        when(employeeMapper.countActiveAdminsForUpdate()).thenReturn(2);
        when(employeeMapper.update(isNull(), any())).thenReturn(1);
        // patch 成功后会重新查一次以返回最新 VO
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "admin", Role.ADMIN, EmployeeStatus.DISABLED));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        EmployeeVO vo = employeeService.patch(TARGET_ID, form);

        Assertions.assertEquals(EmployeeStatus.DISABLED.getCode(), vo.getStatus());
        verify(employeeMapper, times(1)).update(isNull(), any());
    }

    @Test
    @DisplayName("PATCH：停用普通销售不触发管理员保护，不查加锁统计")
    void patchSkipsAdminGuardForNonAdmin() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "sales01", Role.SALES, EmployeeStatus.ON_JOB));
        when(employeeMapper.update(isNull(), any())).thenReturn(1);
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "sales01", Role.SALES, EmployeeStatus.DISABLED));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        employeeService.patch(TARGET_ID, form);

        // 目标不是在职 ADMIN，无需加锁统计，避免无谓的行锁开销
        verify(employeeMapper, never()).countActiveAdminsForUpdate();
        verify(employeeMapper, times(1)).update(isNull(), any());
    }

    @Test
    @DisplayName("PATCH：停用已停用的管理员不触发保护（本就不是在职 ADMIN）")
    void patchSkipsGuardForAlreadyDisabledAdmin() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "admin", Role.ADMIN, EmployeeStatus.DISABLED));
        when(employeeMapper.update(isNull(), any())).thenReturn(1);
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "admin", Role.ADMIN, EmployeeStatus.DISABLED));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        employeeService.patch(TARGET_ID, form);

        verify(employeeMapper, never()).countActiveAdminsForUpdate();
    }

    // ------------------------------------------------------------------
    // PATCH 参数校验
    // ------------------------------------------------------------------

    @Test
    @DisplayName("PATCH：状态与角色都未提供返回 3001")
    void patchRejectsEmptyForm() {
        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(TARGET_ID, new EmployeePatchForm()));

        Assertions.assertEquals(ResultCode.PARAM_INVALID.getCode(), e.getCode());
    }

    @Test
    @DisplayName("PATCH：非法角色编码返回 2003")
    void patchRejectsInvalidRole() {
        EmployeePatchForm form = new EmployeePatchForm();
        form.setRole("SUPERUSER");

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(TARGET_ID, form));

        Assertions.assertEquals(ResultCode.ROLE_NOT_ALLOWED.getCode(), e.getCode());
    }

    @Test
    @DisplayName("PATCH：员工不存在返回 1010")
    void patchRejectsUnknownEmployee() {
        when(employeeMapper.selectById(404L)).thenReturn(null);
        EmployeePatchForm form = new EmployeePatchForm();
        form.setStatus(0);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.patch(404L, form));

        Assertions.assertEquals(ResultCode.EMPLOYEE_NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    @DisplayName("PATCH：调岗与停用不递增 token_version，避免把员工立刻踢下线")
    @SuppressWarnings("unchecked")
    void patchDoesNotBumpTokenVersion() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "sales01", Role.SALES, EmployeeStatus.ON_JOB));
        when(employeeMapper.update(isNull(), any())).thenReturn(1);
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(
                employee(TARGET_ID, "sales01", Role.FINANCE, EmployeeStatus.ON_JOB));
        EmployeePatchForm form = new EmployeePatchForm();
        form.setRole(Role.FINANCE.getCode());

        employeeService.patch(TARGET_ID, form);

        ArgumentCaptor<LambdaUpdateWrapper<Employee>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(employeeMapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();

        // 拦截器每次请求都从 DB 重载 role/status，调岗无需换发 token
        Assertions.assertFalse(sqlSet.contains("token_version"),
                "调岗不应递增 token_version，否则员工会被强制掉线。实际 SET：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("role"), "SET 须包含 role：" + sqlSet);
    }

    // ------------------------------------------------------------------
    // 重置密码
    // ------------------------------------------------------------------

    @Test
    @DisplayName("重置密码成功：递增 token_version 使旧 token 失效")
    @SuppressWarnings("unchecked")
    void resetPasswordBumpsTokenVersion() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(activeAdmin());
        when(employeeMapper.update(isNull(), any())).thenReturn(1);

        ResetPasswordVO vo = employeeService.resetPassword(TARGET_ID);

        Assertions.assertEquals(INITIAL_PASSWORD, vo.getInitialPassword());

        ArgumentCaptor<LambdaUpdateWrapper<Employee>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(employeeMapper, times(1)).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();

        Assertions.assertTrue(sqlSet.contains("token_version"),
                "重置密码必须递增 token_version，否则旧 token 仍可用。实际 SET：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("password"), "SET 须包含 password：" + sqlSet);
        Assertions.assertTrue(sqlSet.contains("must_change_pwd"),
                "SET 须重置强制改密标记：" + sqlSet);
    }

    @Test
    @DisplayName("重置密码：员工不存在返回 1010")
    void resetPasswordRejectsUnknownEmployee() {
        when(employeeMapper.selectById(404L)).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.resetPassword(404L));

        Assertions.assertEquals(ResultCode.EMPLOYEE_NOT_FOUND.getCode(), e.getCode());
    }

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    @Test
    @DisplayName("分页查询：非法角色编码返回空页而非报错")
    void pageQueryReturnsEmptyForInvalidRole() {
        EmployeeQuery query = new EmployeeQuery();
        query.setRole("MANAGER");

        PageResult<EmployeeVO> result = employeeService.pageQuery(query);

        Assertions.assertEquals(0L, result.getTotal());
        Assertions.assertTrue(result.getRecords().isEmpty());
        Assertions.assertNotNull(result.getRecords(), "records 不得为 null（CLAUDE.md 2.3）");
        verify(employeeMapper, never()).selectPage(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("分页查询：返回 VO 列表且不含密码")
    void pageQueryMapsToVo() {
        EmployeeQuery query = new EmployeeQuery();
        query.setKeyword("admin");
        query.setPageNum(1L);
        query.setPageSize(10L);

        Page<Employee> page = Page.of(1L, 10L);
        page.setRecords(List.of(activeAdmin()));
        page.setTotal(1L);
        when(employeeMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);

        PageResult<EmployeeVO> result = employeeService.pageQuery(query);

        Assertions.assertEquals(1L, result.getTotal());
        Assertions.assertEquals(1, result.getRecords().size());
        EmployeeVO vo = result.getRecords().get(0);
        Assertions.assertEquals("admin", vo.getAccount());
        Assertions.assertEquals(Role.ADMIN.getCode(), vo.getRole());
        Assertions.assertEquals(Role.ADMIN.getDesc(), vo.getRoleName());
        Assertions.assertNotNull(vo.getMustChangePwd());
        Assertions.assertNotNull(vo.getLocked());
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("分页查询：锁定期内的员工 locked=true，但不下发锁定截止时间")
    void pageQueryMarksLockedWithoutExposingLockUntil() {
        Employee locked = activeAdmin();
        locked.setLockUntil(LocalDateTime.now().plusMinutes(5));
        EmployeeQuery query = new EmployeeQuery();

        Page<Employee> page = Page.of(1L, 10L);
        page.setRecords(List.of(locked));
        page.setTotal(1L);
        when(employeeMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);

        EmployeeVO vo = employeeService.pageQuery(query).getRecords().get(0);

        Assertions.assertTrue(vo.getLocked());
        // EmployeeVO 上根本没有 lockUntil 字段，防止后续维护误加
        Assertions.assertTrue(
                java.util.Arrays.stream(EmployeeVO.class.getDeclaredFields())
                        .noneMatch(f -> f.getName().toLowerCase().contains("lockuntil")),
                "EmployeeVO 不得暴露 lockUntil，只下发计算后的 locked 布尔值");
    }

    @Test
    @DisplayName("详情：员工不存在返回 1010")
    void detailRejectsUnknownEmployee() {
        when(employeeMapper.selectById(404L)).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.getDetail(404L));

        Assertions.assertEquals(ResultCode.EMPLOYEE_NOT_FOUND.getCode(), e.getCode());
    }

    // ------------------------------------------------------------------
    // 修改资料
    // ------------------------------------------------------------------

    @Test
    @DisplayName("修改资料：账号不可变更")
    void updateKeepsAccountImmutable() {
        Employee existing = employee(TARGET_ID, "zhangsan", Role.SALES, EmployeeStatus.ON_JOB);
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(existing);
        when(employeeMapper.updateById(any(Employee.class))).thenReturn(1);

        EmployeeForm form = validForm();
        form.setName("张三丰");
        // 试图把账号改成别人的
        form.setAccount("lisi");

        employeeService.updateProfile(TARGET_ID, form);

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeMapper).updateById(captor.capture());
        Assertions.assertEquals("zhangsan", captor.getValue().getAccount(),
                "账号是登录凭证与历史数据关联键，修改会导致审计断裂");
        Assertions.assertEquals("张三丰", captor.getValue().getName());
    }

    @Test
    @DisplayName("修改资料：非法角色返回 2003，且不落库")
    void updateRejectsInvalidRole() {
        when(employeeMapper.selectById(TARGET_ID)).thenReturn(activeAdmin());
        EmployeeForm form = validForm();
        form.setRole("BOSS");

        BizException e = Assertions.assertThrows(BizException.class,
                () -> employeeService.updateProfile(TARGET_ID, form));

        Assertions.assertEquals(ResultCode.ROLE_NOT_ALLOWED.getCode(), e.getCode());
        verify(employeeMapper, never()).updateById(any(Employee.class));
    }
}
