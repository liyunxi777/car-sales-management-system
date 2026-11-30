package com.carsales.common.converter;

import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.Role;
import com.carsales.entity.Employee;
import com.carsales.vo.EmployeeVO;

import java.time.LocalDateTime;

/**
 * 员工 Entity → VO 转换。
 *
 * <p>抽成独立类的原因：认证模块（登录、当前用户）与员工管理模块都要输出 {@code EmployeeVO}。
 * 若各自维护一份转换，新增字段时极易只改一处——例如 {@code locked} 字段就会在
 * 另一个模块静默返回 null。集中在此可保证两个模块的出口径完全一致。</p>
 *
 * <p>转换属于纯函数，无状态、不依赖 Spring 容器，故用静态方法而非 Bean。</p>
 */
public final class EmployeeConverter {

    private EmployeeConverter() {
    }

    /**
     * 转换单个员工。
     *
     * <p><b>安全约束</b>：只映射展示所需字段，绝不映射 {@code password}、
     * {@code tokenVersion}、{@code loginFailCount}、{@code lockUntil}。
     * 其中 {@code lockUntil} 换算为布尔 {@code locked}——管理员需要知道账号是否被锁，
     * 但锁定截止时间本身属于服务端安全状态，暴露后攻击者可精确推算爆破窗口。</p>
     *
     * @param employee 员工实体，可为 null
     * @return VO，入参为 null 时返回 null
     */
    public static EmployeeVO toVO(Employee employee) {
        if (employee == null) {
            return null;
        }
        EmployeeVO vo = new EmployeeVO();
        vo.setId(employee.getId());
        vo.setName(employee.getName());
        vo.setAccount(employee.getAccount());

        Role role = employee.getRole();
        vo.setRole(role == null ? null : role.getCode());
        // 角色名/状态名取枚举 desc：枚举是编码字典的事实源，sql/dict.sql 的 name 须与之一致
        vo.setRoleName(role == null ? null : role.getDesc());

        vo.setPhone(employee.getPhone());

        EmployeeStatus status = employee.getStatus();
        vo.setStatus(status == null ? null : status.getCode());
        vo.setStatusName(status == null ? null : status.getDesc());

        vo.setMustChangePwd(isMustChangePwd(employee));
        vo.setLocked(isLocked(employee, LocalDateTime.now()));
        vo.setRemark(employee.getRemark());
        vo.setLastLoginTime(employee.getLastLoginTime());
        vo.setCreateTime(employee.getCreateTime());
        return vo;
    }

    /** 是否需强制改密（Integer 标记转 boolean，null 视为不需要） */
    public static boolean isMustChangePwd(Employee employee) {
        return employee != null
                && employee.getMustChangePwd() != null
                && employee.getMustChangePwd() == 1;
    }

    /**
     * 是否处于登录锁定期。
     *
     * @param employee 员工实体
     * @param now 基准时间，由调用方传入以便测试注入固定时钟
     */
    public static boolean isLocked(Employee employee, LocalDateTime now) {
        return employee != null
                && employee.getLockUntil() != null
                && employee.getLockUntil().isAfter(now);
    }
}
