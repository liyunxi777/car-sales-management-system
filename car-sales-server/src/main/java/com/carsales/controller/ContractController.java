package com.carsales.controller;

import com.carsales.annotation.RequireRole;
import com.carsales.common.enums.Role;
import com.carsales.common.results.PageResult;
import com.carsales.common.results.Result;
import com.carsales.dto.ContractForm;
import com.carsales.dto.ContractQuery;
import com.carsales.service.ContractService;
import com.carsales.vo.ContractVO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 合同接口（FR-6.1 ~ FR-6.5）。
 *
 * <p>契约：{@code docs/api/08-合同管理-接口契约.md}。</p>
 */
@Validated
@RestController
@RequestMapping("/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    /** 分页查询（ADMIN/FINANCE 全部，SALES 本人） */
    @GetMapping
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<PageResult<ContractVO>> page(@Valid ContractQuery query) {
        return Result.success(contractService.pageQuery(query));
    }

    /** 合同详情 */
    @GetMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.SALES, Role.FINANCE})
    public Result<ContractVO> detail(@PathVariable Long id) {
        return Result.success(contractService.getDetail(id));
    }

    /** 创建合同 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<ContractVO> create(@Valid @RequestBody ContractForm form) {
        return Result.success("合同登记成功", contractService.create(form));
    }

    /** 编辑合同 */
    @PutMapping("/{id}")
    @RequireRole({Role.ADMIN, Role.SALES})
    public Result<ContractVO> update(@PathVariable Long id, @Valid @RequestBody ContractForm form) {
        return Result.success("合同已更新", contractService.update(id, form));
    }

    /** 删除合同（仅 ADMIN，逻辑删除） */
    @DeleteMapping("/{id}")
    @RequireRole(Role.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        contractService.delete(id);
        return Result.success("删除成功", null);
    }
}
