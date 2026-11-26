package com.carsales.interceptor;

import com.carsales.annotation.RequireRole;
import com.carsales.common.context.LoginUser;
import com.carsales.common.context.UserContext;
import com.carsales.common.enums.Role;
import com.carsales.common.exception.ForbiddenException;
import com.carsales.common.results.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * 角色拦截器：校验处理类/方法上的 {@link RequireRole}。
 *
 * <p>方法上的注解优先于类上的注解；未标注则不限制角色（仅需登录）。
 * 数据归属校验不在此处，必须由 Service 层显式完成。</p>
 */
@Slf4j
@Component
public class RoleInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        HandlerMethod handlerMethod = (HandlerMethod) handler;

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = AnnotatedElementUtils.findMergedAnnotation(
                    handlerMethod.getBeanType(), RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }

        LoginUser loginUser = UserContext.require();
        Role current = loginUser.getRole();
        boolean allowed = current != null && Arrays.asList(requireRole.value()).contains(current);
        if (!allowed) {
            log.warn("拒绝访问：user={}, role={}, uri={}",
                    loginUser.getAccount(), current, request.getRequestURI());
            throw new ForbiddenException(ResultCode.FORBIDDEN);
        }
        return true;
    }
}