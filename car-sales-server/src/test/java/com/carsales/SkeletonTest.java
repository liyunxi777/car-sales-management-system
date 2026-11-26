package com.carsales;

import com.carsales.common.enums.AlertHandleStatus;
import com.carsales.common.enums.EmployeeStatus;
import com.carsales.common.enums.EventType;
import com.carsales.common.enums.OrderAction;
import com.carsales.common.enums.OrderStatus;
import com.carsales.common.enums.Role;
import com.carsales.common.enums.StockChangeReason;
import com.carsales.common.enums.VehicleStatus;
import com.carsales.common.util.PasswordUtil;
import com.carsales.config.AppProperties;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * 骨架自检：枚举编码与 sql/dict.sql 对齐、BCrypt 强度与 sql/init.sql 一致。
 */
class SkeletonTest {

    @Test
    void enumCodesMatchDict() {
        Assertions.assertEquals(1, EmployeeStatus.ON_JOB.getCode());
        Assertions.assertEquals(0, EmployeeStatus.DISABLED.getCode());
        Assertions.assertEquals(6, OrderStatus.CANCELED.getCode());
        Assertions.assertEquals(8, OrderAction.DELIVER.getCode());
        Assertions.assertEquals(8, StockChangeReason.MANUAL_RESUME.getCode());
        Assertions.assertEquals(1, AlertHandleStatus.UNHANDLED.getCode());
        Assertions.assertEquals(4, VehicleStatus.STOPPED.getCode());
        Assertions.assertEquals("ADMIN", Role.ADMIN.getCode());
        Assertions.assertEquals(EventType.ORDER_CANCELED, EventType.of("ORDER_CANCELED"));
        Assertions.assertEquals(OrderStatus.REJECTED, OrderStatus.of(5));
        Assertions.assertNull(OrderStatus.ofNullable(99));
    }

    @Test
    void bcryptStrengthMatchesInitSql() {
        AppProperties props = new AppProperties();
        PasswordUtil passwordUtil = new PasswordUtil(props);
        String encoded = passwordUtil.encode("Admin@123");
        // sql/init.sql 中 admin 的哈希前缀为 $2a$10$，强度必须一致
        Assertions.assertTrue(encoded.startsWith("$2a$10$"), encoded);
        Assertions.assertTrue(passwordUtil.matches("Admin@123", encoded));
        Assertions.assertFalse(passwordUtil.matches("wrong", encoded));
    }
}