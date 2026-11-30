package com.carsales.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.carsales.common.results.PageResult;
import com.carsales.dto.EmployeeForm;
import com.carsales.dto.EmployeePatchForm;
import com.carsales.dto.EmployeeQuery;
import com.carsales.entity.Employee;
import com.carsales.vo.EmployeeCreateVO;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.ResetPasswordVO;

/**
 * 员工服务。
 *
 * <p>登录态校验部分（{@link #getByIdIgnoreStatus}）供 {@code AuthInterceptor} 使用；
 * 员工管理部分对应需求 5.9 的 FR-9.1 ~ FR-9.3，契约见
 * {@code docs/api/03-员工管理-接口契约.md}。</p>
 */
public interface EmployeeService extends IService<Employee> {

    /**
     * 按 ID 查询员工（含账号/密码等登录字段），供拦截器使用。
     *
     * <p>与 {@code getById} 的区别：此处需要拿到全部字段且不信任登录态，
     * 但同样遵守逻辑删除过滤。</p>
     */
    Employee getByIdIgnoreStatus(Long id);

    /**
     * 分页查询员工（仅 ADMIN）。
     *
     * @param query 查询条件与分页参数
     * @return 分页结果，records 永不为 null
     */
    PageResult<EmployeeVO> pageQuery(EmployeeQuery query);

    /**
     * 查询员工详情（仅 ADMIN）。
     *
     * @throws com.carsales.common.exception.BizException 1010 员工不存在
     */
    EmployeeVO getDetail(Long id);

    /**
     * 新增员工（FR-9.1）。
     *
     * <p>密码不由调用方指定：统一用配置的初始密码，并置 {@code must_change_pwd=1}
     * 强制首次登录改密。</p>
     *
     * @return 新员工信息与初始密码明文（仅本次返回）
     * @throws com.carsales.common.exception.BizException 3005 账号已存在、2003 角色非法
     */
    EmployeeCreateVO create(EmployeeForm form);

    /**
     * 全量修改基本资料（姓名/电话/备注）。
     *
     * <p>{@code account} 不可修改，{@code role}/{@code status} 须走 {@link #patch}。</p>
     *
     * <p>方法名刻意不叫 {@code update}：避免与 {@code IService.update(Wrapper)} 形成
     * 语义完全不同的重载（那个返回 boolean 且按条件批量更新），减少误用风险。</p>
     *
     * @throws com.carsales.common.exception.BizException 1010 员工不存在、2003 角色非法
     */
    EmployeeVO updateProfile(Long id, EmployeeForm form);

    /**
     * 部分修改状态与角色（FR-9.2 离职停用、FR-9.3 角色变更立即生效）。
     *
     * <p>含两道保护：不得对自己停用/调岗（1012）；不得使系统失去最后一名在职 ADMIN（1011）。</p>
     *
     * @throws com.carsales.common.exception.BizException 1010 / 1011 / 1012 / 2003 / 3001
     */
    EmployeeVO patch(Long id, EmployeePatchForm form);

    /**
     * 重置密码为初始密码，并递增 token_version 使其旧 token 立即失效。
     *
     * @return 初始密码明文（仅本次返回）
     * @throws com.carsales.common.exception.BizException 1010 员工不存在、1012 不得重置自己
     */
    ResetPasswordVO resetPassword(Long id);
}
