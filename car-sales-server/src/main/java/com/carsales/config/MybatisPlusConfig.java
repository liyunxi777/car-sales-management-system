package com.carsales.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.incrementer.IKeyGenerator;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置：分页 + 乐观锁 + 主键生成器策略。
 *
 * <p>乐观锁用于车辆库存、订单、库存预警等并发敏感表（见 CLAUDE.md 3.2）。</p>
 */
@Configuration
public class MybatisPlusConfig {

    /** 单页最大条数，防止前端传入超大 pageSize 拖垮数据库 */
    private static final long MAX_PAGE_SIZE = 200L;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 乐观锁必须配置在分页之前
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(MAX_PAGE_SIZE);
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);

        return interceptor;
    }

    /**
     * 自 3.3.0 起 MyBatis-Plus 不再自动注入雪花 ID。
     * 本工程主键统一 AUTO_INCREMENT，这里显式声明数据库自增策略。
     */
    @Bean
    public IKeyGenerator keyGenerator() {
        return new MysqlKeyGenerator();
    }

    /** MySQL 自增主键生成器：JDBC 3.x 取回自增主键 */
    private static class MysqlKeyGenerator implements IKeyGenerator {

        @Override
        public String executeSql(String incrementerName) {
            return "SELECT LAST_INSERT_ID()";
        }

        @Override
        public DbType dbType() {
            return DbType.MYSQL;
        }
    }
}