package com.carsales.service;

import com.carsales.vo.DictItemVO;

import java.util.List;

/**
 * 字典服务：为前端下拉框与编码译名提供「编码 ↔ 名称」数据（CLAUDE.md 2.5）。
 *
 * <p>接口契约见 {@code docs/api/02-编码字典-接口契约.md}。</p>
 */
public interface DictService {

    /**
     * 按字典编码查询启用的字典项，按 sortNo 升序。
     *
     * <p>未知 {@code dictCode} 返回空集合而不抛错：前端字典 store 请求失败时会降级为空数组，
     * 抛业务码只会让页面无谓弹错；此处记 warn 日志留痕，便于发现拼写错误。</p>
     *
     * @param dictCode 字典编码 = Java 枚举类名，如 OrderStatus、Role、EventType
     * @return 字典项列表，无数据时返回空集合，禁止返回 null（CLAUDE.md 2.9）
     */
    List<DictItemVO> listItems(String dictCode);
}
