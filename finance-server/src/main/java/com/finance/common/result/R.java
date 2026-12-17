package com.finance.common.result;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回体
 * <p>
 * 所有接口统一返回 R 结构：code + msg + data。
 * 前端只需判断 code 是否为 200，即可统一处理成功与失败。
 */
@Data
public class R<T> implements Serializable {

    private Integer code;

    private String msg;

    private T data;

    public static <T> R<T> ok() {
        return build(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMsg(), null);
    }

    public static <T> R<T> ok(T data) {
        return build(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMsg(), data);
    }

    public static <T> R<T> ok(String msg, T data) {
        return build(ResultCode.SUCCESS.getCode(), msg, data);
    }

    public static <T> R<T> fail(String msg) {
        return build(ResultCode.BUSINESS_ERROR.getCode(), msg, null);
    }

    public static <T> R<T> fail(Integer code, String msg) {
        return build(code, msg, null);
    }

    public static <T> R<T> fail(ResultCode resultCode) {
        return build(resultCode.getCode(), resultCode.getMsg(), null);
    }

    public static <T> R<T> build(Integer code, String msg, T data) {
        R<T> r = new R<>();
        r.setCode(code);
        r.setMsg(msg);
        r.setData(data);
        return r;
    }
}
