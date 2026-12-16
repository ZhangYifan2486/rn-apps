package com.example.javacustom.utils;

import com.example.javacustom.config.SecurityProperties;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 登录失败次数限制（防暴力破解）。
 * <p>
 * 使用 Redis 计数器实现：同一用户名在统计窗口内连续失败达到阈值后即被锁定，
 * 登录成功后计数清零。用户名统一转小写，避免大小写绕过。
 */
@Component
@RequiredArgsConstructor
public class LoginAttemptGuard {

    /** Redis key 前缀 */
    public static final String FAIL_KEY_PREFIX = "java-custom:login:fail:";

    private final StringRedisTemplate stringRedisTemplate;

    private final SecurityProperties securityProperties;

    /**
     * 校验账号是否已被锁定，已锁定则抛出异常。
     *
     * @param username 登录用户名
     */
    public void checkNotLocked(String username) {
        String key = buildKey(username);
        String value = stringRedisTemplate.opsForValue().get(key);
        if (!StringUtils.hasText(value)) {
            return;
        }
        int failCount;
        try {
            failCount = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            stringRedisTemplate.delete(key);
            return;
        }
        if (failCount < securityProperties.getLogin().getMaxFailCount()) {
            return;
        }
        Long ttlMinutes = stringRedisTemplate.getExpire(key, TimeUnit.MINUTES);
        long remaining = ttlMinutes == null || ttlMinutes <= 0
                ? securityProperties.getLogin().getLockMinutes()
                : ttlMinutes;
        throw new BusinessException(ApiResponse.CODE_TOO_MANY_REQUESTS,
                "登录失败次数过多，账号已锁定，请 " + remaining + " 分钟后再试");
    }

    /**
     * 记录一次登录失败。
     *
     * @param username 登录用户名
     */
    public void recordFailure(String username) {
        String key = buildKey(username);
        Long count = stringRedisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            stringRedisTemplate.expire(key, Duration.ofMinutes(securityProperties.getLogin().getLockMinutes()));
        }
    }

    /**
     * 登录成功后清除失败计数。
     *
     * @param username 登录用户名
     */
    public void clear(String username) {
        stringRedisTemplate.delete(buildKey(username));
    }

    /**
     * 计算剩余可尝试次数（用于提示，未锁定不足时返回剩余次数）。
     *
     * @param username 登录用户名
     * @return 剩余可尝试次数
     */
    public int remainingAttempts(String username) {
        String value = stringRedisTemplate.opsForValue().get(buildKey(username));
        int max = securityProperties.getLogin().getMaxFailCount();
        if (!StringUtils.hasText(value)) {
            return max;
        }
        try {
            return Math.max(max - Integer.parseInt(value), 0);
        } catch (NumberFormatException e) {
            return max;
        }
    }

    private String buildKey(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return FAIL_KEY_PREFIX + normalized;
    }
}
