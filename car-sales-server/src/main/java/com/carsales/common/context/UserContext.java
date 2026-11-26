package com.carsales.common.context;

import com.carsales.common.exception.AuthException;
import com.carsales.common.results.ResultCode;

/**
 * 当前请求的登录用户容器（ThreadLocal）。
 *
 * <p>拦截器在请求开始时写入、finally 中必须调用 {@link #clear()} 清理，
 * 避免线程池复用导致用户信息串号。</p>
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    /** 取当前用户，未登录返回 null */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 取当前用户，未登录抛 401 */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new AuthException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long getUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getId();
    }

    public static Long requireUserId() {
        return require().getId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}