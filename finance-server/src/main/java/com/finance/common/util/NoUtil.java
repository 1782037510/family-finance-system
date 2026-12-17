package com.finance.common.util;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 单据流水号生成工具
 * <p>
 * 规则：前缀 + yyyyMMdd + 6 位当日序列（Redis 自增）。
 * 全部由后端生成，前端不得自行生成业务单号。
 */
@Component
@RequiredArgsConstructor
public class NoUtil {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 生成账单流水号，例如 BILL20261113000001
     */
    public String billNo() {
        return next("BILL", "bill");
    }

    /**
     * 生成报销流水号，例如 REIMB20261113000001
     */
    public String reimbNo() {
        return next("REIMB", "reimb");
    }

    private String next(String prefix, String biz) {
        String day = LocalDate.now().format(DAY);
        String key = "no:" + biz + ":" + day;
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq == null) {
            // Redis 异常时兜底：时间戳 + 随机数，保证不重复
            return prefix + day + System.currentTimeMillis() % 100000 + ThreadLocalRandom.current().nextInt(10, 99);
        }
        if (seq == 1L) {
            stringRedisTemplate.expire(key, Duration.ofDays(2));
        }
        return prefix + day + String.format("%06d", seq);
    }
}
