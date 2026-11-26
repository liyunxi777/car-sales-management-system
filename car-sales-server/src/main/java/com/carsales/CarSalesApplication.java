package com.carsales;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 汽车销售管理系统后端启动类。
 *
 * <p>启动前请确认数据库已按 sql/schema.sql → sql/dict.sql → sql/init.sql 的顺序初始化，
 * 详见 CLAUDE.md 第四节。</p>
 */
@SpringBootApplication
@MapperScan("com.carsales.mapper")
public class CarSalesApplication {

    public static void main(String[] args) {
        SpringApplication.run(CarSalesApplication.class, args);
    }
}