package com.carsales.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.common.results.PageResult;
import com.carsales.dto.StockAlertQuery;
import com.carsales.mapper.StockAlertMapper;
import com.carsales.service.VehicleModelService;
import com.carsales.vo.StockAlertVO;
import com.carsales.websocket.MessagePushService;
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

import java.util.ArrayList;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 库存预警分页 modelId 过滤测试（docs/api/05 §四.7）。
 *
 * <p>覆盖：空结果结构正确（records 为空数组而非 null）；不传 modelId 时查询条件不变；
 * 传 modelId 时原样下传 Mapper。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockAlertServiceImplTest {

    @Mock
    private StockAlertMapper stockAlertMapper;

    @Mock
    private VehicleModelService vehicleModelService;

    @Mock
    private MessagePushService messagePushService;

    private StockAlertServiceImpl stockAlertService;

    @BeforeEach
    void setUp() {
        stockAlertService = new StockAlertServiceImpl(vehicleModelService, messagePushService);
        ReflectionTestUtils.setField(stockAlertService, "baseMapper", stockAlertMapper);
    }

    private StockAlertQuery query(Integer handleStatus, Integer alertType, Long modelId) {
        StockAlertQuery query = new StockAlertQuery();
        query.setHandleStatus(handleStatus);
        query.setAlertType(alertType);
        query.setModelId(modelId);
        query.setPageNum(1L);
        query.setPageSize(10L);
        return query;
    }

    @Test
    @DisplayName("空结果：total=0 且 records 为空数组（不返回 null）")
    void pageQuery_emptyResult() {
        Page<StockAlertVO> page = new Page<>(1, 10);
        page.setTotal(0);
        page.setRecords(new ArrayList<>());
        when(stockAlertMapper.selectAlertPage(any(), any())).thenReturn(page);

        PageResult<StockAlertVO> result = stockAlertService.pageQuery(query(1, null, 5L));

        Assertions.assertEquals(0L, result.getTotal());
        Assertions.assertNotNull(result.getRecords());
        Assertions.assertTrue(result.getRecords().isEmpty());
    }

    @Test
    @DisplayName("不传 modelId：原有查询条件不变（modelId 为 null，不额外过滤）")
    void pageQuery_withoutModelId_keepsBehavior() {
        Page<StockAlertVO> page = new Page<>(1, 10);
        page.setTotal(0);
        page.setRecords(new ArrayList<>());
        when(stockAlertMapper.selectAlertPage(any(), any())).thenReturn(page);

        stockAlertService.pageQuery(query(1, 2, null));

        ArgumentCaptor<StockAlertQuery> captor = ArgumentCaptor.forClass(StockAlertQuery.class);
        verify(stockAlertMapper).selectAlertPage(any(), captor.capture());
        StockAlertQuery sent = captor.getValue();
        Assertions.assertEquals(Integer.valueOf(1), sent.getHandleStatus());
        Assertions.assertEquals(Integer.valueOf(2), sent.getAlertType());
        Assertions.assertNull(sent.getModelId());
    }

    @Test
    @DisplayName("传 modelId：原样下传 Mapper 作为车型精确过滤")
    void pageQuery_withModelId_passesFilter() {
        Page<StockAlertVO> page = new Page<>(1, 10);
        page.setTotal(0);
        page.setRecords(new ArrayList<>());
        when(stockAlertMapper.selectAlertPage(any(), any())).thenReturn(page);

        stockAlertService.pageQuery(query(null, null, 7L));

        ArgumentCaptor<StockAlertQuery> captor = ArgumentCaptor.forClass(StockAlertQuery.class);
        verify(stockAlertMapper).selectAlertPage(any(), captor.capture());
        Assertions.assertEquals(Long.valueOf(7L), captor.getValue().getModelId());
    }
}
