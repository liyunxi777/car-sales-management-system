package com.carsales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carsales.entity.DictItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 字典项 Mapper。
 *
 * <p>字典是低频变更的静态编码表，查询走 MyBatis-Plus 内置方法即可，
 * 不需要自定义 XML。</p>
 */
@Mapper
public interface DictItemMapper extends BaseMapper<DictItem> {
}
