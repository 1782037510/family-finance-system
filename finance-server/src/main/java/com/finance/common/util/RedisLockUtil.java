package com.finance.common.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Redis 分布式锁工具
 * <p>
 * 解决三件事：
 * 1. 并发重复提交（同一业务短时间只允许一个请求执行）；
 * 2. 并发超预算（预算校验 + 插入单据必须串行）；
 * 3. 锁误删（释放时用 Lua 校验持有人标识，保证原子性）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisLockUtil {

    /**
     * 释放锁的 Lua 脚本：只有当前线程持有的锁才允许删除
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end
            """, Long.class);

    private static final long RETRY_INTERVAL_MILLIS = 100L;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 当前线程持有的锁标识：key -> holderToken
     */
    private final ThreadLocal<Map<String, String>> holder = ThreadLocal.withInitial(HashMap::new);

    /**
     * 尝试加锁
     *
     * @param key            锁键，建议格式 lock:业务:业务键
     * @param waitSeconds    最长等待秒数，0 表示只尝试一次
     * @param leaseSeconds   锁自动释放时间，防止死锁
     * @return 是否获取成功
     */
    public boolean tryLock(String key, long waitSeconds, long leaseSeconds) {
        String token = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + waitSeconds * 1000L;

        do {
            Boolean ok = stringRedisTemplate.opsForValue()
                    .setIfAbsent(key, token, Duration.ofSeconds(leaseSeconds));
            if (Boolean.TRUE.equals(ok)) {
                holder.get().put(key, token);
                return true;
            }
            if (System.currentTimeMillis() >= deadline) {
                return false;
            }
            sleep();
        } while (true);
    }

    /**
     * 默认等待 3 秒、租期 30 秒
     */
    public boolean tryLock(String key) {
        return tryLock(key, 3, 30);
    }

    /**
     * 释放锁（Lua 原子校验并删除）
     */
    public void unlock(String key) {
        Map<String, String> map = holder.get();
        String token = map.get(key);
        if (token == null) {
            return;
        }
        try {
            stringRedisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(key), token);
        } catch (Exception e) {
            log.warn("释放分布式锁失败, key={}", key, e);
        } finally {
            map.remove(key);
            if (map.isEmpty()) {
                holder.remove();
            }
        }
    }

    private void sleep() {
        try {
            Thread.sleep(RETRY_INTERVAL_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
