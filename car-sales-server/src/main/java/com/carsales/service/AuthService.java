package com.carsales.service;

import com.carsales.dto.ChangePasswordForm;
import com.carsales.dto.LoginForm;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.LoginVO;
import com.carsales.vo.TokenVO;

/**
 * 认证服务：登录、续签、改密、当前用户（需求 5.1，FR-1.1 ~ FR-1.5）。
 *
 * <p>接口契约见 {@code docs/api/01-认证登录-接口契约.md}，该文件是事实源，
 * 改签名或改字段必须同步契约文档与前端 {@code src/api/auth.js}（CLAUDE.md 2.10）。</p>
 */
public interface AuthService {

    /**
     * 账号密码登录（FR-1.1）。
     *
     * <p>业务规则：</p>
     * <ul>
     *   <li>账号不存在与密码错误返回同一业务码 1004，不暴露账号是否存在；</li>
     *   <li>停用账号返回 1005；</li>
     *   <li>连续失败达阈值后锁定（FR-1.3：5 次锁 10 分钟），锁定期间返回 1006；</li>
     *   <li>登录成功清零失败计数、更新最近登录时间并签发 JWT。</li>
     * </ul>
     *
     * @param form 账号密码
     * @return token 与登录人信息
     */
    LoginVO login(LoginForm form);

    /**
     * 获取当前登录人信息（FR-1.2 / FR-8.1）。
     *
     * <p>供前端刷新页面后恢复登录态。本方法<b>不</b>因 {@code must_change_pwd=1} 抛错，
     * 而是在返回值中给出 {@code mustChangePwd=true}，由前端引导改密——否则前端拿不到状态会陷入死循环。</p>
     *
     * @param employeeId 当前登录人 ID（取自 UserContext）
     * @return 员工信息
     */
    EmployeeVO getCurrentUser(Long employeeId);

    /**
     * 修改本人密码（FR-1.5 / FR-8.2），必须验证原密码。
     *
     * <p>成功后 {@code token_version + 1}，使当前及所有旧 token 立即失效，
     * 前端须清登录态重新登录。</p>
     *
     * @param employeeId 当前登录人 ID
     * @param form 原密码与新密码
     */
    void changePassword(Long employeeId, ChangePasswordForm form);

    /**
     * 续签 token（FR-1.4：30 分钟<b>无操作</b>退出，有操作即滑动续期）。
     *
     * @param employeeId 当前登录人 ID
     * @return 新 token 与有效期
     */
    TokenVO refreshToken(Long employeeId);

    /**
     * 退出登录留痕（FR-1.4）。
     *
     * <p>JWT 无状态，服务端不维护黑名单，本方法只记日志、<b>不递增 token_version</b>：
     * 递增会把同一账号的其他标签页/终端连带踢下线，与 FR-11.2「同一员工多连接均推送」冲突。
     * 真正的登出由前端清除本地 token 并关闭 WebSocket 完成。</p>
     *
     * @param employeeId 当前登录人 ID
     */
    void logout(Long employeeId);
}
