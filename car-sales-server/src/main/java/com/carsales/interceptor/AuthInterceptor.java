package com.carsales.interceptor;

import com.carsales.annotation.AllowMustChangePwd;
import com.carsales.annotation.Anonymous;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.AuthException;
import com.carsales.common.exception.BizException;
import com.carsales.common.results.ResultCode;
import com.carsales.common.util.JwtUtil;
import com.carsales.entity.Employee;
import com.carsales.service.EmployeeService;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 登录拦截器：解析 JWT → 载入员工 → 写入 {@link UserContext}。
 *
 * <p>校验点：</p>
 * <ol>
 *   <li>token 存在且签名、有效期合法；</li>
 *   <li>员工存在且为「在职」，否则 401；</li>
 *   <li>token 中的 {@code ver} 与员工当前 token_version 一致，
 *       改密或被管理员重置密码后旧 token 立即失效。</li>
 * </ol>
 *
 * <p>请求结束（含异常）必须在 finally 清理 ThreadLocal，防止线程复用串号。</p>
 */
@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final EmployeeService employeeService;

    public AuthInterceptor(JwtUtil jwtUtil, EmployeeService employeeService) {
        this.jwtUtil = jwtUtil;
        this.employeeService = employeeService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 非 Controller 方法（静态资源、错误页）直接放行
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        HandlerMethod handlerMethod = (HandlerMethod) handler;
        if (handlerMethod.hasMethodAnnotation(Anonymous.class)
                || handlerMethod.getBeanType().isAnnotationPresent(Anonymous.class)) {
            return true;
        }

        String token = jwtUtil.resolveToken(request.getHeader(jwtUtil.getHeaderName()));
        if (token == null) {
            throw new AuthException(ResultCode.UNAUTHORIZED);
        }
        Claims claims = jwtUtil.parse(token);
        if (claims == null) {
            throw new AuthException(ResultCode.TOKEN_INVALID);
        }

        Long employeeId;
        try {
            employeeId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new AuthException(ResultCode.TOKEN_INVALID);
        }

        Employee employee = employeeService.getByIdIgnoreStatus(employeeId);
        if (employee == null) {
            throw new AuthException(ResultCode.UNAUTHORIZED);
        }
        if (employee.getStatus() != null
                && employee.getStatus() == com.carsales.common.enums.EmployeeStatus.DISABLED) {
            throw new AuthException(ResultCode.ACCOUNT_DISABLED);
        }

        Integer tokenVersion = claims.get("ver", Integer.class);
        if (employee.getTokenVersion() != null && !employee.getTokenVersion().equals(tokenVersion)) {
            throw new AuthException(ResultCode.TOKEN_EXPIRED);
        }

        // 强制修改密码拦截（FR-1.3 / FR-9.1）：首次登录或密码被重置后，
        // 除 @AllowMustChangePwd 标注的接口（current-user、change-password）外全部拦下，
        // 否则用户能绕过改密直接使用业务功能。
        // 抛 BizException 而非 AuthException：1009 走 HTTP 200 + 业务码，
        // 前端据此引导改密；若抛 401 会被前端当成登录失效清掉 token，陷入死循环。
        if (employee.getMustChangePwd() != null && employee.getMustChangePwd() == 1
                && !handlerMethod.hasMethodAnnotation(AllowMustChangePwd.class)
                && !handlerMethod.getBeanType().isAnnotationPresent(AllowMustChangePwd.class)) {
            throw new BizException(ResultCode.PASSWORD_NEED_CHANGE);
        }

        UserContext.set(new LoginUser(employee.getId(), employee.getName(),
                employee.getAccount(), employee.getRole()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}