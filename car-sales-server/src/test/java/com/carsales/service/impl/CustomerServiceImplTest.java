package com.carsales.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.CustomerStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.ResultCode;
import com.carsales.dto.CustomerQuery;
import com.carsales.mapper.CustomerMapper;
import com.carsales.mapper.EmployeeMapper;
import com.carsales.mapper.FollowRecordMapper;
import com.carsales.service.CustomerService;
import com.carsales.vo.CustomerVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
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

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户分页 followDue 筛选测试（FR-3.6 今日待跟进 / 逾期提醒）。
 *
 * <p>覆盖要求：</p>
 * <ul>
 *   <li>TODAY 区间 [今日 00:00:00, 明日 00:00:00)（含 00:00:00 与 23:59:59）；</li>
 *   <li>OVERDUE 区间 &lt; 今日 00:00:00（含昨日 23:59:59）；</li>
 *   <li>强制 status=1（已成交/已流失不进），next_follow_time 为空由 Mapper XML 排除；</li>
 *   <li>SALES 传他人 salesId 无效；非法 followDue 返回 3001。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CustomerServiceImplTest {

    private static final Long SALES_ID = 10L;

    private static final Long OTHER_SALES_ID = 99L;

    private static final ZoneId ZONE_SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private FollowRecordMapper followRecordMapper;

    @Mock
    private EmployeeMapper employeeMapper;

    private CustomerServiceImpl customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerServiceImpl(followRecordMapper, employeeMapper);
        ReflectionTestUtils.setField(customerService, "baseMapper", customerMapper);

        Page<CustomerVO> page = new Page<>(1, 1);
        page.setTotal(0);
        page.setRecords(new ArrayList<>());
        when(customerMapper.selectCustomerPage(any(), any(), any(), any())).thenReturn(page);

        UserContext.set(new LoginUser(SALES_ID, "张销售", "sales01", Role.SALES));
    }

    @AfterEach
    void tearDown() {
        // ThreadLocal 必须清理，避免污染同 JVM 内的其他测试（CLAUDE.md 2.6）
        UserContext.clear();
    }

    private CustomerQuery query(String followDue, Integer status, Long salesId) {
        CustomerQuery query = new CustomerQuery();
        query.setFollowDue(followDue);
        query.setStatus(status);
        query.setSalesId(salesId);
        query.setPageNum(1L);
        query.setPageSize(10L);
        return query;
    }

    // ------------------------------------------------------------------
    // 区间边界（固定基准日，验证「归 TODAY / 归 OVERDUE」的归属）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("TODAY：今日 00:00:00 与 23:59:59 归今日，昨日 23:59:59 不归今日")
    void todayRangeBoundaries() {
        LocalDate today = LocalDate.of(2026, 12, 17);
        CustomerServiceImpl.FollowDueRange range =
                CustomerServiceImpl.resolveFollowDueRange(CustomerService.FOLLOW_DUE_TODAY, today);

        Assertions.assertEquals(LocalDateTime.of(2026, 12, 17, 0, 0, 0), range.getStart());
        Assertions.assertEquals(LocalDateTime.of(2026, 12, 18, 0, 0, 0), range.getEnd());
        Assertions.assertTrue(range.contains(LocalDateTime.of(2026, 12, 17, 0, 0, 0)));
        Assertions.assertTrue(range.contains(LocalDateTime.of(2026, 12, 17, 23, 59, 59)));
        Assertions.assertFalse(range.contains(LocalDateTime.of(2026, 12, 16, 23, 59, 59)));
        // 明日 00:00:00 属于明日，不属于今日（右开区间）
        Assertions.assertFalse(range.contains(LocalDateTime.of(2026, 12, 18, 0, 0, 0)));
    }

    @Test
    @DisplayName("OVERDUE：昨日 23:59:59 归逾期，今日 00:00:00 不归逾期")
    void overdueRangeBoundaries() {
        LocalDate today = LocalDate.of(2026, 12, 17);
        CustomerServiceImpl.FollowDueRange range =
                CustomerServiceImpl.resolveFollowDueRange(CustomerService.FOLLOW_DUE_OVERDUE, today);

        Assertions.assertNull(range.getStart());
        Assertions.assertEquals(LocalDateTime.of(2026, 12, 17, 0, 0, 0), range.getEnd());
        Assertions.assertTrue(range.contains(LocalDateTime.of(2026, 12, 16, 23, 59, 59)));
        Assertions.assertFalse(range.contains(LocalDateTime.of(2026, 12, 17, 0, 0, 0)));
    }

    // ------------------------------------------------------------------
    // Service 侧：状态强制、数据范围、非法值
    // ------------------------------------------------------------------

    @Test
    @DisplayName("TODAY：强制 status=1、SALES 覆盖他人 salesId，并传入今日区间")
    void followDueToday_forcesStatusAndSalesScope() {
        customerService.pageQuery(query(CustomerService.FOLLOW_DUE_TODAY, CustomerStatus.DEALT.getCode(),
                OTHER_SALES_ID));

        ArgumentCaptor<CustomerQuery> queryCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(customerMapper).selectCustomerPage(any(), queryCaptor.capture(),
                startCaptor.capture(), endCaptor.capture());

        CustomerQuery sent = queryCaptor.getValue();
        Assertions.assertEquals(CustomerService.FOLLOW_DUE_TODAY, sent.getFollowDue());
        // 已成交不入提醒：前端传入的 status=2 被覆盖为跟进中
        Assertions.assertEquals(CustomerStatus.FOLLOWING.getCode(), sent.getStatus());
        // SALES 只能查本人客户
        Assertions.assertEquals(SALES_ID, sent.getSalesId());

        LocalDate today = LocalDate.now(ZONE_SHANGHAI);
        Assertions.assertEquals(today.atStartOfDay(), startCaptor.getValue());
        Assertions.assertEquals(today.plusDays(1).atStartOfDay(), endCaptor.getValue());
    }

    @Test
    @DisplayName("OVERDUE：强制 status=1，区间只有上界（今日 00:00:00）")
    void followDueOverdue_hasOnlyUpperBound() {
        customerService.pageQuery(query(CustomerService.FOLLOW_DUE_OVERDUE, null, null));

        ArgumentCaptor<CustomerQuery> queryCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(customerMapper).selectCustomerPage(any(), queryCaptor.capture(),
                startCaptor.capture(), endCaptor.capture());

        Assertions.assertEquals(CustomerStatus.FOLLOWING.getCode(), queryCaptor.getValue().getStatus());
        Assertions.assertNull(startCaptor.getValue());
        Assertions.assertEquals(LocalDate.now(ZONE_SHANGHAI).atStartOfDay(), endCaptor.getValue());
    }

    @Test
    @DisplayName("非法 followDue：抛 3001，且不调用 Mapper（不静默返回全量）")
    void invalidFollowDue_rejected() {
        BizException exception = Assertions.assertThrows(BizException.class,
                () -> customerService.pageQuery(query("WEEK", null, null)));

        Assertions.assertEquals(ResultCode.PARAM_INVALID.getCode(), exception.getCode());
        verify(customerMapper, never()).selectCustomerPage(any(), any(), any(), any());
    }

    @Test
    @DisplayName("followDue 为空：不覆盖 status、不传时间区间，保持既有行为")
    void blankFollowDue_keepsExistingBehavior() {
        PageResult<CustomerVO> result = customerService.pageQuery(query("", CustomerStatus.DEALT.getCode(), null));

        Assertions.assertNotNull(result.getRecords());

        ArgumentCaptor<CustomerQuery> queryCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        ArgumentCaptor<LocalDateTime> startCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> endCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(customerMapper).selectCustomerPage(any(), queryCaptor.capture(),
                startCaptor.capture(), endCaptor.capture());

        Assertions.assertNull(queryCaptor.getValue().getFollowDue());
        Assertions.assertEquals(CustomerStatus.DEALT.getCode(), queryCaptor.getValue().getStatus());
        Assertions.assertNull(startCaptor.getValue());
        Assertions.assertNull(endCaptor.getValue());
    }

    @Test
    @DisplayName("SALES 传他人 salesId 无效（无 followDue 时同样强制本人）")
    void salesCannotQueryOthers() {
        customerService.pageQuery(query(null, null, OTHER_SALES_ID));

        ArgumentCaptor<CustomerQuery> queryCaptor = ArgumentCaptor.forClass(CustomerQuery.class);
        verify(customerMapper).selectCustomerPage(any(), queryCaptor.capture(), any(), any());
        Assertions.assertEquals(SALES_ID, queryCaptor.getValue().getSalesId());
    }

    // ------------------------------------------------------------------
    // Mapper XML：SQL 侧兜底条件（单测不连库，用契约断言守住）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Mapper XML：followDue 分支排除空跟进时间并按 next_follow_time 升序")
    void mapperXml_guardsFollowDueConditions() throws Exception {
        String xml = readMapperXml();

        // next_follow_time 为空表示未约定跟进时间，不进入提醒
        Assertions.assertTrue(xml.contains("AND c.next_follow_time IS NOT NULL"),
                "followDue 分支必须排除 next_follow_time 为空的客户");
        Assertions.assertTrue(xml.contains("AND c.next_follow_time &gt;= #{followStart}"),
                "今日待跟进需要左闭下界");
        Assertions.assertTrue(xml.contains("AND c.next_follow_time &lt; #{followEnd}"),
                "区间为左闭右开，截止时间用 <");
        Assertions.assertTrue(xml.contains("ORDER BY c.next_follow_time ASC, c.id ASC"),
                "followDue 非空时按下次跟进时间升序");
        Assertions.assertTrue(xml.contains("ORDER BY c.create_time DESC, c.id DESC"),
                "followDue 为空时保持创建时间倒序");
    }

    private String readMapperXml() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/mapper/CustomerMapper.xml")) {
            Assertions.assertNotNull(in, "CustomerMapper.xml 应存在于 classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
