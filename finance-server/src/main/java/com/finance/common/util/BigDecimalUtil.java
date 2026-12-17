package com.finance.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 金额计算工具
 * <p>
 * 财务系统硬性规范：所有金额运算必须走 BigDecimal，禁止 double / float。
 * 默认保留 2 位小数，四舍五入（HALF_UP）。
 */
public final class BigDecimalUtil {

    public static final int DEFAULT_SCALE = 2;

    private BigDecimalUtil() {
    }

    public static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal add(BigDecimal a, BigDecimal b) {
        return nullToZero(a).add(nullToZero(b)).setScale(DEFAULT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal subtract(BigDecimal a, BigDecimal b) {
        return nullToZero(a).subtract(nullToZero(b)).setScale(DEFAULT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal multiply(BigDecimal a, BigDecimal b) {
        return nullToZero(a).multiply(nullToZero(b)).setScale(DEFAULT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal divide(BigDecimal a, BigDecimal b) {
        if (nullToZero(b).compareTo(BigDecimal.ZERO) == 0) {
            throw new ArithmeticException("除数不能为 0");
        }
        return nullToZero(a).divide(nullToZero(b), DEFAULT_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * a 是否大于 b
     */
    public static boolean gt(BigDecimal a, BigDecimal b) {
        return nullToZero(a).compareTo(nullToZero(b)) > 0;
    }

    /**
     * a 是否大于等于 b
     */
    public static boolean gte(BigDecimal a, BigDecimal b) {
        return nullToZero(a).compareTo(nullToZero(b)) >= 0;
    }

    /**
     * a 是否小于 b
     */
    public static boolean lt(BigDecimal a, BigDecimal b) {
        return nullToZero(a).compareTo(nullToZero(b)) < 0;
    }

    /**
     * 金额格式化：保留 2 位
     */
    public static BigDecimal scale2(BigDecimal value) {
        return nullToZero(value).setScale(DEFAULT_SCALE, RoundingMode.HALF_UP);
    }
}
