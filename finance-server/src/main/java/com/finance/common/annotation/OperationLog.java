package com.finance.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计日志注解
 * <p>
 * 标注在 Controller 写操作上，由 OperateLogAspect 自动记录：
 * 操作人、IP、业务模块、操作类型、入参快照。
 * <p>
 * 注意：与实体类 OperateLog 区分命名，避免同名歧义。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /** 业务模块，例如 账单、报销、用户 */
    String businessType();

    /** 操作类型，例如 新增、修改、审核、删除 */
    String operateType();
}
