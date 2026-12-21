package com.example.javacustom.utils;

import com.example.javacustom.config.SecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * 登录 token 缓存工具，统一管理 Redis key 与过期时间。
 * <p>
 * 存储结构：
 * <ul>
 *     <li>{@code java-custom:login:token:{token}} -> username，用于校验 token 是否仍然有效；</li>
 *     <li>{@code java-custom:login:user:{username}} -> token 集合，用于「一键下线」（改密、删除账号、登出全部设备）。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TokenStore {
    private static final String VISITOR_PREFIX = "java-custom:visitor:token:";

    public void saveVisitor(String token, Long visitorId) {
        stringRedisTemplate.opsForValue().set(VISITOR_PREFIX + token, visitorId.toString(), JwtUtil.VISITOR_TTL);
    }

    public String getVisitorId(String token) {
        return stringRedisTemplate.opsForValue().get(VISITOR_PREFIX + token);
    }

    public void removeVisitor(String token) {
        stringRedisTemplate.delete(VISITOR_PREFIX + token);
    }


    /** Redis 中缓存登录 token 的 key 前缀 */
    public static final String TOKEN_KEY_PREFIX = "java-custom:login:token:";

    /** 用户名 -> token 集合的 key 前缀 */
    public static final String USER_TOKEN_KEY_PREFIX = "java-custom:login:user:";

    private final StringRedisTemplate stringRedisTemplate;

    private final SecurityProperties securityProperties;

    /**
     * 保存 token 与用户名的映射，并维护用户维度的 token 索引。
     *
     * @param token    登录 token
     * @param username 用户名
     */
    public void save(String token, String username) {
        if (!StringUtils.hasText(token) || !StringUtils.hasText(username)) {
            return;
        }
        long ttlHours = ttlHours();
        stringRedisTemplate.opsForValue().set(TOKEN_KEY_PREFIX + token, username, Duration.ofHours(ttlHours));
        String userKey = USER_TOKEN_KEY_PREFIX + username;
        stringRedisTemplate.opsForSet().add(userKey, token);
        stringRedisTemplate.expire(userKey, Duration.ofHours(ttlHours));
    }

    /**
     * 根据 token 获取用户名。
     *
     * @param token 登录 token
     * @return 用户名，不存在或已过期时返回 null
     */
    public String getUsername(String token) {
        return stringRedisTemplate.opsForValue().get(TOKEN_KEY_PREFIX + token);
    }

    /**
     * 判断 token 是否仍然有效（Redis 中存在且未过期）。
     *
     * @param token 登录 token
     * @return true 表示有效
     */
    public boolean exists(String token) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(TOKEN_KEY_PREFIX + token));
    }

    /**
     * 删除单个 token（退出登录时使用）。
     *
     * @param token 登录 token
     */
    public void remove(String token) {
        if (!StringUtils.hasText(token)) {
            return;
        }
        String username = stringRedisTemplate.opsForValue().get(TOKEN_KEY_PREFIX + token);
        stringRedisTemplate.delete(TOKEN_KEY_PREFIX + token);
        if (StringUtils.hasText(username)) {
            stringRedisTemplate.opsForSet().remove(USER_TOKEN_KEY_PREFIX + username, token);
        }
    }

    /**
     * 删除某个用户的全部 token（修改密码、删除账号时强制下线）。
     *
     * @param username 用户名
     * @return 实际删除的 token 数量
     */
    public long removeAllByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            return 0L;
        }
        String userKey = USER_TOKEN_KEY_PREFIX + username;
        Set<String> tokens = stringRedisTemplate.opsForSet().members(userKey);
        long removed = 0L;
        if (tokens != null && !tokens.isEmpty()) {
            List<String> tokenKeys = tokens.stream()
                    .filter(StringUtils::hasText)
                    .map(token -> TOKEN_KEY_PREFIX + token)
                    .toList();
            Long count = stringRedisTemplate.delete(tokenKeys);
            removed = count == null ? 0L : count;
        }
        stringRedisTemplate.delete(userKey);
        return removed;
    }

    /**
     * 查询某个用户当前在线的 token 数量。
     *
     * @param username 用户名
     * @return token 数量
     */
    public long countByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            return 0L;
        }
        Long size = stringRedisTemplate.opsForSet().size(USER_TOKEN_KEY_PREFIX + username);
        return size == null ? 0L : size;
    }

    /**
     * token 缓存有效期（小时），与 JWT 有效期保持一致。
     */
    private long ttlHours() {
        return Math.max(securityProperties.getJwt().getExpireHours(), 1);
    }
}
