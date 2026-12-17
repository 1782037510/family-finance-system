package com.finance.common.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.finance.common.result.R;
import com.finance.common.result.ResultCode;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器
 * <p>
 * 关键作用：异常不外泄堆栈、前后端错误格式统一、日志可追溯。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 未登录 / token 失效
     * <p>
     * 同时把 HTTP 状态码置为 401：前端 axios 会走 error 分支清理登录态，
     * 压测 / 网关 / 监控也能按状态码统计未授权请求，而不是全被算作 200。
     */
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ExceptionHandler(NotLoginException.class)
    public R<Void> handleNotLogin(NotLoginException e) {
        log.warn("未登录访问: {}", e.getMessage());
        return R.fail(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg());
    }

    /**
     * 无功能权限
     */
    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler(NotPermissionException.class)
    public R<Void> handleNotPermission(NotPermissionException e) {
        log.warn("越权访问，缺少权限: {}", e.getPermission());
        return R.fail(ResultCode.PERMISSION_DENIED);
    }

    /**
     * 无角色权限
     */
    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler(NotRoleException.class)
    public R<Void> handleNotRole(NotRoleException e) {
        log.warn("越权访问，缺少角色: {}", e.getRole());
        return R.fail(ResultCode.FORBIDDEN);
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public R<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常: code={}, msg={}", e.getCode(), e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    /**
     * @RequestBody 参数校验失败
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> handleValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = fieldError == null ? ResultCode.PARAM_ERROR.getMsg() : fieldError.getDefaultMessage();
        return R.fail(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    /**
     * 表单 / 参数绑定校验失败
     */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBind(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = fieldError == null ? ResultCode.PARAM_ERROR.getMsg() : fieldError.getDefaultMessage();
        return R.fail(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    /**
     * 缺少必填请求参数（如 GET 未传 bookId）
     * <p>
     * 必须返回 400 参数校验失败，不能落到兜底 500：客户端传错参数是调用方问题，
     * 报成"系统内部错误"会误导排查方向，也会污染服务端错误率指标。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public R<Void> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("缺少必填参数: {}", e.getParameterName());
        return R.fail(ResultCode.PARAM_ERROR.getCode(), "缺少必填参数: " + e.getParameterName());
    }

    /**
     * 参数类型不匹配（如 bookId 传了 abc）
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public R<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配: name={}, value={}", e.getName(), e.getValue());
        return R.fail(ResultCode.PARAM_ERROR.getCode(), "参数类型不正确: " + e.getName());
    }

    /**
     * 请求体不是合法 JSON / 字段类型不匹配
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public R<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return R.fail(ResultCode.PARAM_ERROR.getCode(), "请求体格式不正确，请检查 JSON 结构与字段类型");
    }

    /**
     * 方法级参数约束校验失败（@Validated + @NotNull 等）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public R<Void> handleConstraintViolation(ConstraintViolationException e) {
        String msg = e.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getMessage())
                .orElse(ResultCode.PARAM_ERROR.getMsg());
        log.warn("参数约束校验失败: {}", msg);
        return R.fail(ResultCode.PARAM_ERROR.getCode(), msg);
    }

    /**
     * 请求方法不支持（如用 POST 调只支持 GET 的接口）
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public R<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMessage());
        return R.fail(ResultCode.PARAM_ERROR.getCode(), "请求方法不支持: " + e.getMethod());
    }

    /**
     * 接口路径不存在
     * <p>
     * 之前落到兜底 Exception 里被报成 500「系统内部错误」，把"调用方路径写错"误判为"服务端故障"，
     * 既误导排查也让错误率指标失真。这里单独返回 404。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public R<Void> handleNoResource(NoResourceFoundException e) {
        log.warn("接口路径不存在: {} {}", e.getHttpMethod(), e.getResourcePath());
        return R.fail(ResultCode.NOT_FOUND.getCode(), "接口不存在: " + e.getResourcePath());
    }

    /**
     * 上传文件超过限制
     * <p>
     * Tomcat 的 FileSizeLimitExceededException 会被包装成 MultipartException 抛出，
     * 落到兜底异常里就变成"系统内部错误"，用户完全不知道是文件太大。
     */
    @ExceptionHandler(MultipartException.class)
    public R<Void> handleMultipart(MultipartException e) {
        log.warn("上传文件超限: {}", e.getMessage());
        return R.fail(ResultCode.PARAM_ERROR.getCode(), "上传文件过大，单个票据请控制在 10MB 以内");
    }

    /**
     * 唯一索引冲突
     * <p>
     * 兜底：即使业务层漏了查重，也不该把"名字重复"报成系统失败，
     * 否则用户只看到"系统内部错误"，根本不知道该改什么。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public R<Void> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一约束冲突: {}", e.getMessage());
        return R.fail(ResultCode.BUSINESS_ERROR.getCode(), "数据已存在，请勿重复提交");
    }

    /**
     * 兜底异常：不返回堆栈细节
     */
    @ExceptionHandler(Exception.class)
    public R<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return R.fail(ResultCode.SYSTEM_ERROR);
    }
}
