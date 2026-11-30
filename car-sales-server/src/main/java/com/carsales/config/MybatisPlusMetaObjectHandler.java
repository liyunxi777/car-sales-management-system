package com.carsales.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.carsales.common.context.UserContext;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 审计字段自动填充。
 *
 * <p>createBy/updateBy 取 {@link UserContext} 中的当前登录用户 ID 的字符串形式
 * （审计列为 {@code VARCHAR(64)}，需容纳 {@code 'system'} 等非登录态来源，
 * 见 {@link com.carsales.common.entity.BaseEntity}）；
 * 无登录态（如初始化脚本、定时任务）时留 null，不写入伪数据。</p>
 */
@Component
public class MybatisPlusMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        Long userId = UserContext.getUserId();

        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        if (userId != null) {
            String userKey = String.valueOf(userId);
            this.strictInsertFill(metaObject, "createBy", String.class, userKey);
            this.strictInsertFill(metaObject, "updateBy", String.class, userKey);
        }
        this.strictInsertFill(metaObject, "deleted", Integer.class, 0);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        Long userId = UserContext.getUserId();
        if (userId != null) {
            this.strictUpdateFill(metaObject, "updateBy", String.class, String.valueOf(userId));
        }
    }
}