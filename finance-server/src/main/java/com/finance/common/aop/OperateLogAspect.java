package com.finance.common.aop;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.common.annotation.OperationLog;
import com.finance.common.util.IpUtil;
import com.finance.entity.OperateLog;
import com.finance.mapper.OperateLogMapper;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 操作审计日志切面
 * <p>
 * 财务系统关键要求：谁、什么时候、从哪个 IP、做了什么操作，必须留痕。
 * 日志写入失败不能影响主业务，因此全部包裹在 try-catch 中。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperateLogAspect {

    private final OperateLogMapper operateLogMapper;

    private final ObjectMapper objectMapper;

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        Throwable throwable = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable t) {
            throwable = t;
            throw t;
        } finally {
            try {
                saveLog(joinPoint, operationLog, throwable);
            } catch (Exception e) {
                log.warn("审计日志写入失败，不影响主流程", e);
            } finally {
                OperateLogContext.clear();
            }
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, OperationLog annotation, Throwable throwable) {
        OperateLog record = new OperateLog();

        Long userId = 0L;
        String username = "anonymous";
        try {
            if (StpUtil.isLogin()) {
                userId = StpUtil.getLoginIdAsLong();
                Object sessionName = StpUtil.getSession().get("username");
                username = sessionName == null ? String.valueOf(StpUtil.getLoginIdDefaultNull())
                        : String.valueOf(sessionName);
            }
        } catch (Exception ignored) {
            // 未登录场景下仍记录一条匿名日志
        }
        record.setUserId(userId);
        record.setUsername(username);
        record.setIp(IpUtil.getIp());
        record.setBusinessType(annotation.businessType());
        record.setOperateType(annotation.operateType());
        record.setTraceId(MDC.get("traceId"));
        record.setOperateTime(LocalDateTime.now());

        // 入参快照：过滤掉 Servlet 对象，避免序列化失败
        try {
            Object[] args = joinPoint.getArgs();
            String argsJson = objectMapper.writeValueAsString(
                    Arrays.stream(args)
                            .filter(a -> a != null && !(a instanceof ServletRequest) && !(a instanceof ServletResponse))
                            .toArray());
            record.setAfterData(truncate(argsJson));
        } catch (Exception e) {
            record.setAfterData("[参数序列化失败]");
        }

        // 修改前快照：service 在改动前通过 OperateLogContext 放进来，是真实旧值
        Object before = OperateLogContext.getBefore();
        if (before != null) {
            try {
                record.setBeforeData(truncate(objectMapper.writeValueAsString(before)));
            } catch (Exception e) {
                record.setBeforeData("[旧值序列化失败]");
            }
        } else if (throwable != null) {
            record.setBeforeData(truncate("异常: " + throwable.getMessage()));
        }

        operateLogMapper.insert(record);
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > 4000 ? text.substring(0, 4000) : text;
    }
}
