package com.example.javacustom.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 安全相关配置，对应 application.yml 中的 app.security.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    /** JWT 相关配置 */
    private Jwt jwt = new Jwt();

    /** 密码策略 */
    private Password password = new Password();

    /** 登录防爆破 */
    private Login login = new Login();

    /** 安全响应头 */
    private Headers headers = new Headers();

    /**
     * JWT 配置。
     */
    @Data
    public static class Jwt {

        /** 签名密钥，长度至少 32 字节（HS256 要求），生产环境必须替换 */
        private String secret = "replace-with-your-own-random-jwt-secret-at-least-32-chars";

        /** token 有效期（小时） */
        private int expireHours = 24;

        /** 签发者标识 */
        private String issuer = "java-custom";
    }

    /**
     * 密码策略配置。
     */
    @Data
    public static class Password {

        /** 最小长度 */
        private int minLength = 6;

        /** 最大长度，避免超长输入带来的额外开销 */
        private int maxLength = 64;

        /** 是否要求同时包含字母和数字 */
        private boolean requireComplexity = false;

        /** PBKDF2 迭代次数，越大越安全、登录越慢 */
        private int iterations = 100000;
    }

    /**
     * 登录失败锁定配置。
     */
    @Data
    public static class Login {

        /** 连续失败多少次后锁定账号 */
        private int maxFailCount = 5;

        /** 锁定时长（分钟），也是失败计数的统计窗口 */
        private int lockMinutes = 15;
    }

    /**
     * 安全响应头配置。
     */
    @Data
    public static class Headers {

        /** 是否开启安全响应头 */
        private boolean enabled = true;

        /** X-Frame-Options 取值，如 DENY / SAMEORIGIN */
        private String frameOptions = "DENY";

        /** Referrer-Policy 取值 */
        private String referrerPolicy = "no-referrer";
    }
}
