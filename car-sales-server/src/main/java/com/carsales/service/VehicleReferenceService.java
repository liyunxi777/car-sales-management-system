package com.carsales.service;

import java.util.Collection;
import java.util.Map;

/**
 * 车辆引用检查服务（只读，跨模块）。
 *
 * <p>存在的理由：品牌车型模块要落地 FR-9.6「被车辆档案引用后不可删除」，
 * 但车辆管理模块本期尚未开发。按 CLAUDE.md 2.1「跨模块调用走 Service，
 * 不允许 A 模块的 Service 直接注入 B 模块的 Mapper」，品牌车型模块不得直接查 {@code t_vehicle}，
 * 因此把这部分只读能力收敛到本接口。</p>
 *
 * <p>待车辆模块开发时，它拥有自己的 {@code Vehicle} 实体与 {@code VehicleMapper}，
 * 本接口签名保持不变、调用方无需改动。</p>
 */
public interface VehicleReferenceService {

    /**
     * 统计引用指定车型的未删除车辆数。
     *
     * @param modelId 车型 ID，为 null 时返回 0
     * @return 车辆数，>= 0
     */
    long countByModelId(Long modelId);

    /**
     * 批量统计多个车型的被引用数，供列表页一次性标记 {@code referenced} 字段。
     *
     * <p>刻意提供批量方法：列表页若逐行调用 {@link #countByModelId} 会产生 N+1 查询，
     * 20 行就是 20 次往返。</p>
     *
     * @param modelIds 车型 ID 集合，为空时返回空 Map
     * @return {@code {modelId: 车辆数}}，只包含车辆数 > 0 的条目；不返回 null
     */
    Map<Long, Long> countByModelIds(Collection<Long> modelIds);

    /**
     * 统计某品牌下（经由其车型关联）的未删除车辆总数。
     *
     * <p>预留给品牌级校验与后续库存统计使用。当前品牌删除只校验「是否还有车型」
     * （见契约 §四.7），不直接校验车辆，故本方法暂无调用方；
     * 保留签名是为了让品牌侧的引用语义与车型侧对称，避免后续新增时再改接口。</p>
     *
     * @param brandId 品牌 ID，为 null 时返回 0
     * @return 车辆数，>= 0
     */
    long countByBrandId(Long brandId);
}
