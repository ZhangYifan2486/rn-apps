package com.example.javacustom.utils;

import com.example.javacustom.config.SecurityProperties;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/**
 * 密码强度校验工具，规则来自 {@code app.security.password} 配置。
 */
public final class PasswordPolicy {

    private static final Pattern LETTER_PATTERN = Pattern.compile("[A-Za-z]");

    private static final Pattern DIGIT_PATTERN = Pattern.compile("\\d");

    private PasswordPolicy() {
    }

    /**
     * 校验密码是否符合强度要求，不符合时抛出业务异常。
     *
     * @param rawPassword 明文密码
     * @param policy      密码策略配置
     */
    public static void validate(String rawPassword, SecurityProperties.Password policy) {
        if (!StringUtils.hasText(rawPassword)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "密码不能为空");
        }
        int minLength = policy.getMinLength();
        if (minLength > 0 && rawPassword.length() < minLength) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "密码长度不能少于 " + minLength + " 位");
        }
        int maxLength = policy.getMaxLength();
        if (maxLength > 0 && rawPassword.length() > maxLength) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "密码长度不能超过 " + maxLength + " 位");
        }
        if (policy.isRequireComplexity()
                && !(LETTER_PATTERN.matcher(rawPassword).find() && DIGIT_PATTERN.matcher(rawPassword).find())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "密码必须同时包含字母和数字");
        }
    }
}
