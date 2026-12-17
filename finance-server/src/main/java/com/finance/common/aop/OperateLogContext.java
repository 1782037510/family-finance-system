package com.finance.common.aop;

/**
 * 审计日志「修改前快照」的线程内传递。
 * <p>
 * 切面在 controller 方法外包裹，拿不到 service 里查出来的旧实体；
 * 需要留痕的 service 在改动前把旧值放进来，切面在 finally 里取走并落库，
 * 这样「修改前 / 修改后」就是真实字段值，而不是入参或异常文本。
 * <p>
 * 只在同一线程内有效，方法结束由切面清理，避免线程池复用时串数据。
 */
public final class OperateLogContext {

    private static final ThreadLocal<Object> BEFORE = new ThreadLocal<>();

    private OperateLogContext() {
    }

    public static void setBefore(Object snapshot) {
        BEFORE.set(snapshot);
    }

    public static Object getBefore() {
        return BEFORE.get();
    }

    public static void clear() {
        BEFORE.remove();
    }
}