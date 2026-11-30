package com.carsales.controller;

import com.carsales.annotation.AllowMustChangePwd;
import com.carsales.annotation.Anonymous;
import com.carsales.common.context.UserContext;
import com.carsales.common.results.Result;
import com.carsales.dto.ChangePasswordForm;
import com.carsales.dto.LoginForm;
import com.carsales.service.AuthService;
import com.carsales.vo.EmployeeVO;
import com.carsales.vo.LoginVO;
import com.carsales.vo.TokenVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 认证接口（需求 5.1，FR-1.1 ~ FR-1.5）。
 *
 * <p>接口契约：{@code docs/api/01-认证登录-接口契约.md}（事实源）；
 * 前端封装：{@code car-sales-web/src/api/auth.js}。三者须同步（CLAUDE.md 2.10）。</p>
 *
 * <p>路径前缀 {@code /api} 由 {@code WebConfigurer#configurePathMatch} 统一注入，
 * 此处只写 {@code /auth}。仅 {@code /auth/login} 免登录。</p>
 */
@Validated
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 登录（FR-1.1）。唯一免登录接口。
     *
     * <p>返回 HTTP 200 而非 201：2.3 规定 201 仅用于「POST 新增资源」，
     * 而 JWT 无状态、项目无会话表，登录签发的是凭证而非可寻址资源。</p>
     *
     * @param form 账号密码
     * @return token + 登录人信息
     */
    @Anonymous
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginForm form) {
        return Result.success("登录成功", authService.login(form));
    }

    /**
     * 获取当前登录人信息（FR-8.1）。
     *
     * <p>标注 {@link AllowMustChangePwd}：前端要靠返回的 {@code mustChangePwd}
     * 才知道该把用户引导去改密，若一并拦截会陷入无限 1009。</p>
     */
    @AllowMustChangePwd
    @GetMapping("/current-user")
    public Result<EmployeeVO> currentUser() {
        return Result.success(authService.getCurrentUser(UserContext.requireUserId()));
    }

    /**
     * 修改本人密码（FR-1.5 / FR-8.2），必须验证原密码。
     *
     * <p>成功后 token_version+1，旧 token 全部失效，前端须清登录态重新登录。</p>
     */
    @AllowMustChangePwd
    @PostMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordForm form) {
        authService.changePassword(UserContext.requireUserId(), form);
        return Result.success("密码修改成功，请重新登录", null);
    }

    /**
     * 续签 token（FR-1.4：30 分钟无操作退出，有操作即滑动续期）。
     *
     * <p>需携带仍然有效的 token；过期时由拦截器直接返回 401。</p>
     */
    @PostMapping("/refresh")
    public Result<TokenVO> refresh() {
        return Result.success(authService.refreshToken(UserContext.requireUserId()));
    }

    /**
     * 退出登录（FR-1.4）。服务端只留痕，实际登出由前端清 token + 关 WebSocket 完成。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout(UserContext.requireUserId());
        return Result.success("已退出登录", null);
    }
}
