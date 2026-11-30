package com.carsales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carsales.common.enums.EnableStatus;
import com.carsales.entity.DictItem;
import com.carsales.mapper.DictItemMapper;
import com.carsales.service.DictService;
import com.carsales.vo.DictItemVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 字典服务实现。
 *
 * <p>字典是低频变更的静态编码表，数据量小（当前 25 个字典 / 102 条字典项），
 * 直接查库即可；如后续出现性能问题，再考虑加 Spring Cache，本期不引入（CLAUDE.md 1.2：
 * 不随意引入新依赖）。</p>
 */
@Slf4j
@Service
public class DictServiceImpl implements DictService {

    private final DictItemMapper dictItemMapper;

    public DictServiceImpl(DictItemMapper dictItemMapper) {
        this.dictItemMapper = dictItemMapper;
    }

    @Override
    public List<DictItemVO> listItems(String dictCode) {
        List<DictItem> items = dictItemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getDictCode, dictCode)
                // 停用的字典项不进下拉框；但历史数据译码由前端缓存或导出侧处理
                .eq(DictItem::getEnabled, EnableStatus.ENABLED.getCode())
                .orderByAsc(DictItem::getSortNo));

        if (items.isEmpty()) {
            // 未知编码不视为错误，但留痕以便发现拼写问题或字典未初始化
            log.warn("字典无可用项：dictCode={}（请核对 sql/dict.sql 是否已执行、编码是否拼写正确）", dictCode);
        }
        return items.stream().map(this::toVO).collect(Collectors.toList());
    }

    private DictItemVO toVO(DictItem item) {
        DictItemVO vo = new DictItemVO();
        vo.setValue(item.getValue());
        vo.setName(item.getName());
        vo.setSortNo(item.getSortNo());
        vo.setRemark(item.getRemark());
        return vo;
    }
}
