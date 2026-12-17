package com.finance.common.result;

import lombok.Getter;

/**
 * 业务状态码枚举
 * <p>
 * 约定：200 成功；4xx 客户端 / 权限问题；5xx 服务端问题；1xxx 业务自定义错误。
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),

    PARAM_ERROR(400, "参数校验失败"),
    UNAUTHORIZED(401, "未登录或登录已失效"),
    FORBIDDEN(403, "无访问权限"),
    NOT_FOUND(404, "资源不存在"),

    BUSINESS_ERROR(1000, "业务处理失败"),
    SYSTEM_ERROR(500, "系统内部错误"),

    /* ------- 用户与权限 ------- */
    LOGIN_FAIL(1001, "账号或密码错误"),
    ACCOUNT_DISABLED(1002, "账号已被禁用"),
    ACCOUNT_LOCKED(1003, "账号已锁定，请稍后再试"),
    SECOND_PWD_ERROR(1004, "资金操作密码错误"),
    PERMISSION_DENIED(1005, "没有该操作权限"),

    /* ------- 单据与预算 ------- */
    BUDGET_EXCEED(1101, "该分类本月预算不足"),
    BILL_NO_DUPLICATE(1102, "单据号重复，请勿重复提交"),
    REIMB_STATUS_CHANGED(1103, "单据状态已变更，请刷新后重试"),
    REIMB_NOT_PENDING(1104, "该报销单不在待审核状态"),
    BOOK_DISABLED(1105, "账套已停用"),

    /* ------- 并发与请求 ------- */
    REPEAT_SUBMIT(1201, "请勿重复提交"),
    LOCK_FAIL(1202, "系统繁忙，请稍后重试"),
    RATE_LIMIT(1203, "操作过于频繁，请稍后再试"),

    /* ------- 文件 ------- */
    FILE_TYPE_NOT_ALLOWED(1301, "不支持的文件类型"),
    FILE_TOO_LARGE(1302, "文件大小超出限制"),
    FILE_UPLOAD_FAIL(1303, "文件上传失败");

    private final Integer code;

    private final String msg;

    ResultCode(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}
