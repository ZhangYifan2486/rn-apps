package com.example.javacustom.utils;

import com.example.javacustom.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具（Spring Bean）。
 * <p>
 * 安全要点：
 * <ul>
 *     <li>签名密钥来自配置 {@code app.security.jwt.secret}，不再硬编码在代码里；</li>
 *     <li>token 只存放用户名及必要的主体类型，不携带密码（含密文）信息；</li>
 *     <li>有效期来自配置 {@code app.security.jwt.expire-hours}。</li>
 * </ul>
 */
@Component
public class JwtUtil {
    public static final java.time.Duration VISITOR_TTL = java.time.Duration.ofDays(30);

    public String generateVisitorToken(Long visitorId) {
        long now = System.currentTimeMillis();
        return Jwts.builder().issuer(issuer).subject(visitorId.toString())
                .id(java.util.UUID.randomUUID().toString())
                .claim(CLAIM_USER_TYPE, "VISITOR")
                .issuedAt(new Date(now)).expiration(new Date(now + VISITOR_TTL.toMillis()))
                .signWith(key).compact();
    }



    /** HS256 要求密钥至少 32 字节（256 位） */
    private static final int MIN_SECRET_BYTES = 32;

    private static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_USER_TYPE = "userType";

    private final SecretKey key;

    private final long expirationMs;

    private final String issuer;

    public JwtUtil(SecurityProperties securityProperties) {
        SecurityProperties.Jwt jwt = securityProperties.getJwt();
        String secret = jwt.getSecret();
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException("app.security.jwt.secret 未配置");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.security.jwt.secret 长度不足，至少需要 " + MIN_SECRET_BYTES + " 个字节（当前 "
                            + secretBytes.length + " 字节）");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.expirationMs = Math.max(jwt.getExpireHours(), 1) * 60L * 60L * 1000L;
        this.issuer = jwt.getIssuer();
    }

    /**
     * 生成兼容旧调用方的 JWT token（仅包含用户名）。
     *
     * @param username 用户名
     * @return token 字符串
     */
    public String generateToken(String username) {
        return generateToken(username, null);
    }

    /**
     * 生成带有身份类型的 JWT，供管理员与职员共用请求拦截器时区分权限主体。
     */
    public String generateToken(String username, String userType) {
        long now = System.currentTimeMillis();
        var builder = Jwts.builder()
                .issuer(issuer)
                .subject(username)
                .claim(CLAIM_USERNAME, username)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs));
        if (StringUtils.hasText(userType)) {
            builder.claim(CLAIM_USER_TYPE, userType);
        }
        return builder.signWith(key).compact();
    }

    /**
     * 解析 JWT token，返回 Claims。
     *
     * @param token token 字符串
     * @return Claims 对象
     * @throws io.jsonwebtoken.ExpiredJwtException token 已过期
     * @throws Exception                           token 非法
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 JWT 中解析用户名（claim: username）。解析失败、过期或非法 token 时返回 null。
     *
     * @param token token 字符串
     * @return 用户名，解析失败时返回 null
     */
    public String getUsernameFromToken(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        try {
            return parseToken(token.trim()).get(CLAIM_USERNAME, String.class);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * token 有效期（毫秒）。
     *
     * @return 有效期毫秒数
     */
    public long getExpirationMs() {
        return expirationMs;
    }

    /**
     * 从 Authorization 请求头中提取 token（支持 "Bearer xxx" 或直接传 token）。
     *
     * @param authorizationHeader Authorization 请求头
     * @return token，未携带时返回 null
     */
    public static String extractTokenFromAuthorizationHeader(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return null;
        }
        String trimmed = authorizationHeader.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return trimmed.substring(7).trim();
        }
        return trimmed;
    }
}
