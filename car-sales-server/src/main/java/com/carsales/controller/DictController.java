package com.carsales.controller;

import com.carsales.common.results.Result;
import com.carsales.service.DictService;
import com.carsales.vo.DictItemVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.constraints.NotBlank;
import java.util.List;

/**
 * 编码字典接口（CLAUDE.md 2.5：下拉选项统一由本接口读取字典表）。
 *
 * <p>接口契约：{@code docs/api/02-编码字典-接口契约.md}；
 * 前端封装：{@code car-sales-web/src/api/dict.js}。</p>
 *
 * <p>需登录访问（需求 3.3：所有接口校验登录态），未在 {@code WebConfigurer} 白名单中。</p>
 */
@Validated
@RestController
@RequestMapping("/dicts")
public class DictController {

    private final DictService dictService;

    public DictController(DictService dictService) {
        this.dictService = dictService;
    }

    /**
     * 按字典编码查询启用的字典项，按 sortNo 升序。
     *
     * @param dictCode 字典编码 = Java 枚举类名，如 OrderStatus、Role、EventType
     * @return 字典项列表；未知编码返回空数组（不报错）
     */
    @GetMapping("/{dictCode}")
    public Result<List<DictItemVO>> listItems(
            @PathVariable @NotBlank(message = "字典编码不能为空") String dictCode) {
        return Result.success(dictService.listItems(dictCode));
    }
}
