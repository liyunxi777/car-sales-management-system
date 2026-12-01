package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.EnableStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.ResultCode;
import com.carsales.config.AppProperties;
import com.carsales.dto.StatusPatchForm;
import com.carsales.dto.VehicleModelForm;
import com.carsales.entity.Brand;
import com.carsales.entity.VehicleModel;
import com.carsales.mapper.BrandMapper;
import com.carsales.mapper.VehicleModelMapper;
import com.carsales.service.VehicleReferenceService;
import com.carsales.vo.VehicleModelVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 品牌车型管理测试（需求 5.9，FR-9.4 ~ FR-9.7；契约 docs/api/04-品牌车型分类-接口契约.md）。
 *
 * <p>重点覆盖三项需求文档未覆盖、经确认采纳的决策，以及 FR-9.6 的删除限制：</p>
 * <ul>
 *   <li>品牌下有车型即拒绝删除（3012）；</li>
 *   <li>停用品牌<b>不</b>级联停用其下车型；</li>
 *   <li>车型被车辆引用后锁定 brand_id（3015）、拒绝删除（3013）；</li>
 *   <li>指导价与预警阈值区间倒挂校验（3016/3017）；</li>
 *   <li>阈值未配置时用系统默认值兜底（FR-9.7）。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BrandModelServiceImplTest {

    private static final Long BRAND_ID = 1L;
    private static final Long MODEL_ID = 10L;
    private static final Long OPERATOR_ID = 99L;

    @Mock
    private BrandMapper brandMapper;

    @Mock
    private VehicleModelMapper vehicleModelMapper;

    @Mock
    private VehicleReferenceService vehicleReferenceService;

    private BrandServiceImpl brandService;
    private VehicleModelServiceImpl modelService;
    private AppProperties appProperties;

    /** 初始化 MyBatis-Plus TableInfo，使 Lambda Wrapper 能解析列名（纯单测无 Spring 上下文） */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Brand.class);
        TableInfoHelper.initTableInfo(assistant, VehicleModel.class);
    }

    @BeforeEach
    void setUp() {
        appProperties = new AppProperties();
        // 固定默认阈值，便于断言兜底结果
        appProperties.getStock().setDefaultAlertMin(2);
        appProperties.getStock().setDefaultAlertMax(20);

        brandService = new BrandServiceImpl(vehicleModelMapper);
        ReflectionTestUtils.setField(brandService, "baseMapper", brandMapper);

        modelService = new VehicleModelServiceImpl(
                brandMapper, vehicleReferenceService, appProperties);
        ReflectionTestUtils.setField(modelService, "baseMapper", vehicleModelMapper);

        UserContext.set(new LoginUser(OPERATOR_ID, "管理员", "admin", Role.ADMIN));
    }

    @AfterEach
    void tearDown() {
        // ThreadLocal 必须清理，避免污染同 JVM 内的其他测试（CLAUDE.md 2.6）
        UserContext.clear();
    }

    // ------------------------------------------------------------------
    // 测试数据
    // ------------------------------------------------------------------

    private Brand brand(Long id, String name, EnableStatus status) {
        Brand b = new Brand();
        b.setId(id);
        b.setBrandName(name);
        b.setStatus(status);
        b.setSortNo(1);
        b.setCreateTime(LocalDateTime.now());
        return b;
    }

    private VehicleModel model(Long id, Long brandId, String name) {
        VehicleModel m = new VehicleModel();
        m.setId(id);
        m.setBrandId(brandId);
        m.setModelName(name);
        m.setStatus(EnableStatus.ENABLED);
        m.setPriceMin(new BigDecimal("100000.00"));
        m.setPriceMax(new BigDecimal("200000.00"));
        m.setCreateTime(LocalDateTime.now());
        return m;
    }

    private VehicleModelForm modelForm() {
        VehicleModelForm form = new VehicleModelForm();
        form.setBrandId(BRAND_ID);
        form.setModelName("凯美瑞");
        form.setPriceMin(new BigDecimal("179800.00"));
        form.setPriceMax(new BigDecimal("269800.00"));
        return form;
    }

    /** 让 getDetail 能返回一个 VO，供 create/update/patchStatus 的返回值断言 */
    private void stubModelDetail(VehicleModelVO vo) {
        when(vehicleModelMapper.selectModelDetail(anyLong())).thenReturn(vo);
        when(vehicleReferenceService.countByModelId(anyLong())).thenReturn(0L);
    }

    private VehicleModelVO modelVO() {
        VehicleModelVO vo = new VehicleModelVO();
        vo.setId(MODEL_ID);
        vo.setBrandId(BRAND_ID);
        vo.setBrandName("丰田");
        vo.setModelName("凯美瑞");
        vo.setStatus(EnableStatus.ENABLED.getCode());
        return vo;
    }

    // ------------------------------------------------------------------
    // 品牌删除前置条件（决策：有车型即拒绝）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("删除品牌：其下有车型时拒绝，返回 3012")
    void deleteBrandRejectsWhenModelsExist() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        // 其下还有 3 个车型（含已停用的）
        when(vehicleModelMapper.selectCount(any())).thenReturn(3L);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> brandService.delete(BRAND_ID));

        Assertions.assertEquals(ResultCode.BRAND_IN_USE.getCode(), e.getCode());
        Assertions.assertTrue(e.getMessage().contains("3"),
                "提示须含具体车型数，便于管理员知道要删多少。实际：" + e.getMessage());
        verify(brandMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除品牌：其下无车型时放行（逻辑删除）")
    void deleteBrandSucceedsWhenNoModels() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        when(vehicleModelMapper.selectCount(any())).thenReturn(0L);
        // MP removeById(id) 内部走 deleteById(entity) 重载（逻辑删除填充），按实体匹配
        when(brandMapper.deleteById(any(Brand.class))).thenReturn(1);

        Assertions.assertDoesNotThrow(() -> brandService.delete(BRAND_ID));
        verify(brandMapper, times(1)).deleteById(any(Brand.class));
    }

    @Test
    @DisplayName("删除品牌：不存在返回 3002")
    void deleteBrandRejectsUnknownBrand() {
        when(brandMapper.selectById(404L)).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> brandService.delete(404L));

        Assertions.assertEquals(ResultCode.DATA_NOT_FOUND.getCode(), e.getCode());
        verify(brandMapper, never()).deleteById(anyLong());
    }

    // ------------------------------------------------------------------
    // 品牌停用不级联（决策：互不影响）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("停用品牌：不级联更新其下车型状态")
    void disableBrandDoesNotCascadeToModels() {
        Brand existing = brand(BRAND_ID, "丰田", EnableStatus.ENABLED);
        when(brandMapper.selectById(BRAND_ID)).thenReturn(existing);
        when(brandMapper.updateById(any(Brand.class))).thenReturn(1);
        when(vehicleModelMapper.selectCount(any())).thenReturn(5L);

        StatusPatchForm form = new StatusPatchForm();
        form.setStatus(0);
        brandService.patchStatus(BRAND_ID, form);

        // 只允许更新品牌自己一行，绝不能触碰 t_vehicle_model
        verify(brandMapper, times(1)).updateById(any(Brand.class));
        verify(vehicleModelMapper, never()).update(any(), any());
        verify(vehicleModelMapper, never()).updateById(any(VehicleModel.class));
        Assertions.assertEquals(EnableStatus.DISABLED, existing.getStatus());
    }

    // ------------------------------------------------------------------
    // 品牌名称唯一性
    // ------------------------------------------------------------------

    @Test
    @DisplayName("新增品牌：名称重复返回 3008")
    void createBrandRejectsDuplicateName() {
        when(brandMapper.selectCount(any())).thenReturn(1L);

        com.carsales.dto.BrandForm form = new com.carsales.dto.BrandForm();
        form.setBrandName("丰田");

        BizException e = Assertions.assertThrows(BizException.class, () -> brandService.create(form));

        Assertions.assertEquals(ResultCode.BRAND_NAME_DUPLICATED.getCode(), e.getCode());
        verify(brandMapper, never()).insert(any(Brand.class));
    }

    @Test
    @DisplayName("新增品牌：服务端固定写入启用状态，不接受前端传值")
    @SuppressWarnings("unchecked")
    void createBrandForcesEnabledStatus() {
        when(brandMapper.selectCount(any())).thenReturn(0L);
        when(brandMapper.insert(any(Brand.class))).thenAnswer(invocation -> {
            Brand saved = invocation.getArgument(0);
            saved.setId(BRAND_ID);
            return 1;
        });

        com.carsales.dto.BrandForm form = new com.carsales.dto.BrandForm();
        form.setBrandName("  丰田  ");

        brandService.create(form);

        org.mockito.ArgumentCaptor<Brand> captor =
                org.mockito.ArgumentCaptor.forClass(Brand.class);
        verify(brandMapper).insert(captor.capture());
        Brand saved = captor.getValue();

        Assertions.assertEquals(EnableStatus.ENABLED, saved.getStatus(),
                "新建品牌必须为启用，避免构造出「新建即停用」的脏数据");
        Assertions.assertEquals("丰田", saved.getBrandName(), "名称须去除首尾空格");
        Assertions.assertEquals(0, saved.getSortNo(), "sortNo 未传时缺省 0");
    }

    // ------------------------------------------------------------------
    // 车型：被车辆引用后锁定 brand_id（决策）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("改车型品牌：已被车辆引用时返回 3015")
    void updateModelRejectsBrandChangeWhenReferenced() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(4L);

        VehicleModelForm form = modelForm();
        form.setBrandId(2L); // 试图改到另一个品牌

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.updateProfile(MODEL_ID, form));

        Assertions.assertEquals(ResultCode.MODEL_BRAND_LOCKED.getCode(), e.getCode());
        Assertions.assertTrue(e.getMessage().contains("4"),
                "提示须含引用车辆数。实际：" + e.getMessage());
        verify(vehicleModelMapper, never()).updateById(any(VehicleModel.class));
    }

    @Test
    @DisplayName("改车型品牌：被引用但 brandId 未变时静默通过（前端整表回传原值不应报错）")
    void updateModelAllowsSameBrandWhenReferenced() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        // 模拟该车型已被车辆引用：只要 brandId 未变，即便被引用也必须放行（不报 3015）
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(2L);
        when(vehicleModelMapper.selectCount(any())).thenReturn(0L);
        when(vehicleModelMapper.updateById(any(VehicleModel.class))).thenReturn(1);
        stubModelDetail(modelVO());

        VehicleModelForm form = modelForm();
        form.setBrandId(BRAND_ID); // 与原值相同

        Assertions.assertDoesNotThrow(() -> modelService.updateProfile(MODEL_ID, form),
                "回传原 brandId 是前端整表提交的常态，不应误报 3015");
        // 品牌未变则正常保存（锁定校验不应拒绝）
        verify(vehicleModelMapper, times(1)).updateById(any(VehicleModel.class));
    }

    @Test
    @DisplayName("改车型品牌：未被引用时允许改，并校验目标品牌存在")
    void updateModelAllowsBrandChangeWhenNotReferenced() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(0L);
        when(brandMapper.selectById(2L)).thenReturn(brand(2L, "大众", EnableStatus.ENABLED));
        when(vehicleModelMapper.selectCount(any())).thenReturn(0L);
        when(vehicleModelMapper.updateById(any(VehicleModel.class))).thenReturn(1);
        stubModelDetail(modelVO());

        VehicleModelForm form = modelForm();
        form.setBrandId(2L);

        Assertions.assertDoesNotThrow(() -> modelService.updateProfile(MODEL_ID, form));
        verify(vehicleModelMapper, times(1)).updateById(any(VehicleModel.class));
    }

    @Test
    @DisplayName("改车型品牌：目标品牌不存在返回 3002")
    void updateModelRejectsUnknownTargetBrand() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(0L);
        when(brandMapper.selectById(999L)).thenReturn(null);

        VehicleModelForm form = modelForm();
        form.setBrandId(999L);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.updateProfile(MODEL_ID, form));

        Assertions.assertEquals(ResultCode.DATA_NOT_FOUND.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).updateById(any(VehicleModel.class));
    }

    // ------------------------------------------------------------------
    // 车型删除（FR-9.6）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("删除车型：被车辆引用时返回 3013，只能停用")
    void deleteModelRejectsWhenReferencedByVehicle() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(2L);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.delete(MODEL_ID));

        Assertions.assertEquals(ResultCode.MODEL_IN_USE.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除车型：无车辆引用时放行（逻辑删除）")
    void deleteModelSucceedsWhenNotReferenced() {
        when(vehicleModelMapper.selectById(MODEL_ID)).thenReturn(model(MODEL_ID, BRAND_ID, "凯美瑞"));
        when(vehicleReferenceService.countByModelId(MODEL_ID)).thenReturn(0L);
        // MP removeById(id) 内部走 deleteById(entity) 重载（逻辑删除填充），按实体匹配
        when(vehicleModelMapper.deleteById(any(VehicleModel.class))).thenReturn(1);

        Assertions.assertDoesNotThrow(() -> modelService.delete(MODEL_ID));
        verify(vehicleModelMapper, times(1)).deleteById(any(VehicleModel.class));
    }

    // ------------------------------------------------------------------
    // 区间校验（数据库有 CHECK 约束，Service 仍需给出可读提示）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("新增车型：指导价下限大于上限返回 3016")
    void createModelRejectsInvertedPriceRange() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        VehicleModelForm form = modelForm();
        form.setPriceMin(new BigDecimal("300000.00"));
        form.setPriceMax(new BigDecimal("200000.00"));

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.create(form));

        Assertions.assertEquals(ResultCode.PRICE_RANGE_INVALID.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).insert(any(VehicleModel.class));
    }

    @Test
    @DisplayName("新增车型：预警下限大于上限返回 3017")
    void createModelRejectsInvertedAlertRange() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        VehicleModelForm form = modelForm();
        form.setStockAlertMin(30);
        form.setStockAlertMax(5);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.create(form));

        Assertions.assertEquals(ResultCode.ALERT_RANGE_INVALID.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).insert(any(VehicleModel.class));
    }

    @Test
    @DisplayName("区间校验：金额相等不算倒挂，且用 compareTo 而非 equals 比较")
    void rangeValidationUsesCompareNotEquals() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        when(vehicleModelMapper.selectCount(any())).thenReturn(0L);
        when(vehicleModelMapper.insert(any(VehicleModel.class))).thenAnswer(invocation -> {
            VehicleModel saved = invocation.getArgument(0);
            saved.setId(MODEL_ID);
            return 1;
        });
        stubModelDetail(modelVO());

        VehicleModelForm form = modelForm();
        // 数值相等但 scale 不同：equals 会判不等，compareTo 判相等（CLAUDE.md 2.9）
        form.setPriceMin(new BigDecimal("200000.0"));
        form.setPriceMax(new BigDecimal("200000.00"));

        Assertions.assertDoesNotThrow(() -> modelService.create(form),
                "价格区间相等是合法配置，不得因 BigDecimal scale 差异误判为倒挂");
    }

    @Test
    @DisplayName("新增车型：品牌不存在返回 3002")
    void createModelRejectsUnknownBrand() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.create(modelForm()));

        Assertions.assertEquals(ResultCode.DATA_NOT_FOUND.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).insert(any(VehicleModel.class));
    }

    @Test
    @DisplayName("新增车型：同品牌下重名返回 3009")
    void createModelRejectsDuplicateNameInSameBrand() {
        when(brandMapper.selectById(BRAND_ID)).thenReturn(brand(BRAND_ID, "丰田", EnableStatus.ENABLED));
        when(vehicleModelMapper.selectCount(any())).thenReturn(1L);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.create(modelForm()));

        Assertions.assertEquals(ResultCode.MODEL_NAME_DUPLICATED.getCode(), e.getCode());
        verify(vehicleModelMapper, never()).insert(any(VehicleModel.class));
    }

    // ------------------------------------------------------------------
    // 预警阈值兜底（FR-9.7）
    // ------------------------------------------------------------------

    @Test
    @DisplayName("阈值兜底：车型未配置时用系统默认值填充 effective 字段")
    void detailFallsBackToDefaultAlertThresholds() {
        VehicleModelVO vo = modelVO();
        vo.setStockAlertMin(null);
        vo.setStockAlertMax(null);
        stubModelDetail(vo);

        VehicleModelVO result = modelService.getDetail(MODEL_ID);

        Assertions.assertNull(result.getStockAlertMin(), "原值须保留 null，供编辑表单区分「未配置」");
        Assertions.assertEquals(2, result.getEffectiveAlertMin(), "未配置时取 app.stock.default-alert-min");
        Assertions.assertEquals(20, result.getEffectiveAlertMax(), "未配置时取 app.stock.default-alert-max");
    }

    @Test
    @DisplayName("阈值兜底：车型已配置时不被默认值覆盖")
    void detailKeepsConfiguredAlertThresholds() {
        VehicleModelVO vo = modelVO();
        vo.setStockAlertMin(5);
        vo.setStockAlertMax(8);
        stubModelDetail(vo);

        VehicleModelVO result = modelService.getDetail(MODEL_ID);

        Assertions.assertEquals(5, result.getEffectiveAlertMin());
        Assertions.assertEquals(8, result.getEffectiveAlertMax());
    }

    @Test
    @DisplayName("阈值兜底：配置为 0 视为已配置，不走默认值")
    void detailTreatsZeroAsConfigured() {
        VehicleModelVO vo = modelVO();
        vo.setStockAlertMin(0);
        vo.setStockAlertMax(0);
        stubModelDetail(vo);

        VehicleModelVO result = modelService.getDetail(MODEL_ID);

        // 0 是合法阈值（意味着该车型不允许有库存），不能用 null 判断以外的口径覆盖它
        Assertions.assertEquals(0, result.getEffectiveAlertMin());
        Assertions.assertEquals(0, result.getEffectiveAlertMax());
    }

    @Test
    @DisplayName("详情：车型不存在返回 3002")
    void detailRejectsUnknownModel() {
        when(vehicleModelMapper.selectModelDetail(404L)).thenReturn(null);

        BizException e = Assertions.assertThrows(BizException.class,
                () -> modelService.getDetail(404L));

        Assertions.assertEquals(ResultCode.DATA_NOT_FOUND.getCode(), e.getCode());
    }

    // ------------------------------------------------------------------
    // 分页与引用标记
    // ------------------------------------------------------------------

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("分页查询：批量标记 referenced，不逐行查询")
    void pageQueryMarksReferencedInBatch() {
        com.carsales.dto.VehicleModelQuery query = new com.carsales.dto.VehicleModelQuery();
        query.setPageNum(1L);
        query.setPageSize(10L);

        VehicleModelVO referenced = modelVO();
        referenced.setModelName("已售车型");
        VehicleModelVO free = modelVO();
        free.setId(11L);
        free.setModelName("在售车型");

        Page<VehicleModelVO> page = Page.of(1L, 10L);
        page.setRecords(List.of(referenced, free));
        page.setTotal(2L);
        when(vehicleModelMapper.selectModelPage(any(Page.class), any())).thenReturn(page);
        when(vehicleReferenceService.countByModelIds(anyCollection()))
                .thenReturn(java.util.Map.of(MODEL_ID, 3L));

        var result = modelService.pageQuery(query);

        Assertions.assertEquals(2L, result.getTotal());
        Assertions.assertTrue(result.getRecords().get(0).getReferenced());
        Assertions.assertEquals(3L, result.getRecords().get(0).getVehicleCount());
        Assertions.assertFalse(result.getRecords().get(1).getReferenced(),
                "批量结果中缺失的 modelId 应按 0 处理");
        Assertions.assertEquals(0L, result.getRecords().get(1).getVehicleCount());
        // 必须走批量方法，不得逐行调用 countByModelId 造成 N+1
        verify(vehicleReferenceService, times(1)).countByModelIds(anyCollection());
        verify(vehicleReferenceService, never()).countByModelId(anyLong());
        // 生效阈值同样要在列表中填充
        Assertions.assertEquals(2, result.getRecords().get(0).getEffectiveAlertMin());
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("分页查询：无数据时返回空页且 records 不为 null")
    void pageQueryReturnsEmptyWithoutNull() {
        com.carsales.dto.VehicleModelQuery query = new com.carsales.dto.VehicleModelQuery();
        Page<VehicleModelVO> page = Page.of(1L, 10L);
        page.setRecords(List.of());
        page.setTotal(0L);
        when(vehicleModelMapper.selectModelPage(any(Page.class), any(com.carsales.dto.VehicleModelQuery.class))).thenReturn(page);

        var result = modelService.pageQuery(query);

        Assertions.assertEquals(0L, result.getTotal());
        Assertions.assertNotNull(result.getRecords(), "records 不得为 null（CLAUDE.md 2.3）");
        Assertions.assertTrue(result.getRecords().isEmpty());
    }

    @Test
    @DisplayName("下拉选项：只返回启用车型，且不分页")
    void optionsReturnsEnabledModelsOnly() {
        when(vehicleModelMapper.selectEnabledOptions(BRAND_ID)).thenReturn(List.of());

        Assertions.assertNotNull(modelService.listOptions(BRAND_ID));
        verify(vehicleModelMapper, times(1)).selectEnabledOptions(BRAND_ID);
        // 下拉不得走分页查询，否则会被静默截断导致用户选不到车型
        verify(vehicleModelMapper, never()).selectModelPage(any(), any());
    }
}
