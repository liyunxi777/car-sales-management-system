package com.carsales.common.enums;

/**
 * 客户意向等级（H / A / B / C），数据库以 CHAR(1) 存储。
 *
 * <p>属于「非 TINYINT」例外字典，见需求文档 6.4.1。</p>
 */
public enum IntentLevel {

    H("H", "高意向"),
    A("A", "较高意向"),
    B("B", "一般意向"),
    C("C", "低意向");

    private final String code;
    private final String desc;

    IntentLevel(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static IntentLevel of(String code) {
        for (IntentLevel level : values()) {
            if (level.code.equals(code)) {
                return level;
            }
        }
        throw new IllegalArgumentException("未知的客户意向等级：" + code);
    }

    public static IntentLevel ofNullable(String code) {
        if (code == null) {
            return null;
        }
        for (IntentLevel level : values()) {
            if (level.code.equals(code)) {
                return level;
            }
        }
        return null;
    }
}