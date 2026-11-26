package com.carsales.common.enums;

/**
 * TINYINT 编码枚举的公共查找工具。
 *
 * <p>各枚举类自带 {@code of(Integer)} / {@code ofNullable(Integer)} 静态方法，
 * 内部委托到本类，避免每个枚举重复写循环。</p>
 */
public final class AbstractCodeEnum {

    private AbstractCodeEnum() {
    }

    /**
     * 按编码查找枚举，找不到抛 {@link IllegalArgumentException}
     * （说明代码里出现了字典之外的魔法值）。
     */
    public static <E extends Enum<E> & IntegerCodeEnum> E of(Class<E> type, Integer code) {
        if (code != null) {
            for (E e : type.getEnumConstants()) {
                if (code.equals(e.getCode())) {
                    return e;
                }
            }
        }
        throw new IllegalArgumentException("未知的 " + type.getSimpleName() + " 编码：" + code);
    }

    /**
     * 按编码查找枚举，找不到返回 null（用于查询条件、可空字段等场景）。
     */
    public static <E extends Enum<E> & IntegerCodeEnum> E ofNullable(Class<E> type, Integer code) {
        if (code == null) {
            return null;
        }
        for (E e : type.getEnumConstants()) {
            if (code.equals(e.getCode())) {
                return e;
            }
        }
        return null;
    }
}