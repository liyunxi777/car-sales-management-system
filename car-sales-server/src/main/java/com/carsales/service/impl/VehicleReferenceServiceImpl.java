package com.carsales.service.impl;

import com.carsales.mapper.VehicleRefMapper;
import com.carsales.service.VehicleReferenceService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 车辆引用检查服务实现（只读）。
 *
 * <p>只读统计，不涉及事务与状态变更，故不加 {@code @Transactional}。</p>
 */
@Service
public class VehicleReferenceServiceImpl implements VehicleReferenceService {

    private final VehicleRefMapper vehicleRefMapper;

    public VehicleReferenceServiceImpl(VehicleRefMapper vehicleRefMapper) {
        this.vehicleRefMapper = vehicleRefMapper;
    }

    @Override
    public long countByModelId(Long modelId) {
        if (modelId == null) {
            return 0L;
        }
        return vehicleRefMapper.countByModelId(modelId);
    }

    @Override
    public Map<Long, Long> countByModelIds(Collection<Long> modelIds) {
        // 空集合直接返回空 Map：否则 XML 的 foreach 会生成 "IN ()" 导致 SQL 语法错误
        if (modelIds == null || modelIds.isEmpty()) {
            return Map.of();
        }
        List<Map<String, Object>> rows = vehicleRefMapper.countByModelIds(modelIds);
        Map<Long, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (Map<String, Object> row : rows) {
            Long modelId = toLong(row.get("modelId"));
            Long count = toLong(row.get("cnt"));
            if (modelId != null) {
                result.put(modelId, count == null ? 0L : count);
            }
        }
        return result;
    }

    @Override
    public long countByBrandId(Long brandId) {
        if (brandId == null) {
            return 0L;
        }
        return vehicleRefMapper.countByBrandId(brandId);
    }

    /**
     * 把 JDBC 返回的数值列转为 Long。
     *
     * <p>不同驱动的 COUNT 列可能返回 Integer / Long / BigInteger，直接强转会 ClassCastException，
     * 故统一经 Number 转换。</p>
     */
    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
