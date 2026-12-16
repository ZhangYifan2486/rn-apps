package com.example.javacustom.utils;

import org.springframework.util.StringUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * 密码加密与校验工具。
 * <p>
 * 新密码统一使用 <b>PBKDF2-HMAC-SHA256 + 随机盐</b> 加密，存储格式为：
 * <pre>pbkdf2$迭代次数$盐(Base64)$密文(Base64)</pre>
 * <p>
 * 同时兼容历史数据的「盐 + MD5」密文（32 位十六进制），
 * 通过 {@link #needsUpgrade(String)} 可识别出旧密文并在登录成功时自动升级为 PBKDF2。
 * <p>
 * 注意：明文/未知格式的存量密码无法通过校验，需要重置密码后才能登录。
 */
public final class PasswordUtil {

    /** PBKDF2 算法名 */
    public static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    /** PBKDF2 密文前缀 */
    public static final String PBKDF2_PREFIX = "pbkdf2";

    /** 默认迭代次数 */
    public static final int DEFAULT_ITERATIONS = 100_000;

    /** 迭代次数上限，防止被篡改的密文拖垮 CPU */
    private static final int MAX_ITERATIONS = 1_000_000;

    /** 随机盐长度（字节） */
    private static final int SALT_BYTES = 16;

    /** 派生密钥长度（位） */
    private static final int KEY_BITS = 256;

    /** 历史 MD5 密文使用的固定盐，仅用于兼容校验 */
    public static final String DEFAULT_SALT = "java-custom";

    /** 32 位十六进制（历史 MD5 密文特征） */
    private static final Pattern LEGACY_MD5_PATTERN = Pattern.compile("^[a-fA-F0-9]{32}$");

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private PasswordUtil() {
    }

    /**
     * 使用默认迭代次数加密密码（PBKDF2，每次生成随机盐）。
     *
     * @param rawPassword 明文密码
     * @return pbkdf2$迭代次数$盐$密文；入参为空时原样返回
     */
    public static String encrypt(String rawPassword) {
        return encrypt(rawPassword, DEFAULT_ITERATIONS);
    }

    /**
     * 使用指定迭代次数加密密码（PBKDF2）。
     *
     * @param rawPassword 明文密码
     * @param iterations  迭代次数，非正数时使用默认值
     * @return 密文；入参为空时原样返回
     */
    public static String encrypt(String rawPassword, int iterations) {
        if (!StringUtils.hasText(rawPassword)) {
            return rawPassword;
        }
        int rounds = iterations > 0 ? iterations : DEFAULT_ITERATIONS;
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(rawPassword, salt, rounds);
        return PBKDF2_PREFIX + "$" + rounds + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    /**
     * 校验明文密码与库中密文是否匹配（自动识别 PBKDF2 / 历史 MD5 两种格式）。
     *
     * @param rawPassword     明文密码
     * @param storedPassword  数据库中存储的密文
     * @return true 表示密码正确
     */
    public static boolean matches(String rawPassword, String storedPassword) {
        if (!StringUtils.hasText(rawPassword) || !StringUtils.hasText(storedPassword)) {
            return false;
        }
        if (isPbkdf2(storedPassword)) {
            return matchesPbkdf2(rawPassword, storedPassword);
        }
        if (LEGACY_MD5_PATTERN.matcher(storedPassword).matches()) {
            // 兼容历史 MD5(盐 + 明文) 密码
            return slowEquals(md5Hex(DEFAULT_SALT + rawPassword), storedPassword);
        }
        // 未知格式（例如历史明文）一律视为不匹配
        return false;
    }

    /**
     * 判断密文是否需要升级为 PBKDF2（即历史算法产生的密文）。
     *
     * @param storedPassword 库中密文
     * @return true 表示登录成功后应重新加密
     */
    public static boolean needsUpgrade(String storedPassword) {
        return StringUtils.hasText(storedPassword) && !isPbkdf2(storedPassword);
    }

    /**
     * 判断字符串是否已经是受支持的密文格式（PBKDF2 或历史 MD5）。
     * 更新接口可用于避免把「回显的密文」二次加密。
     *
     * @param text 待判断字符串
     * @return true 表示看起来已经是密文
     */
    public static boolean isEncrypted(String text) {
        return StringUtils.hasText(text)
                && (isPbkdf2(text) || LEGACY_MD5_PATTERN.matcher(text).matches());
    }

    /**
     * 是否为 PBKDF2 格式密文。
     */
    private static boolean isPbkdf2(String text) {
        return StringUtils.hasText(text) && text.startsWith(PBKDF2_PREFIX + "$");
    }

    /**
     * 校验 PBKDF2 密文。
     */
    private static boolean matchesPbkdf2(String rawPassword, String storedPassword) {
        try {
            String[] parts = storedPassword.split("\\$");
            if (parts.length != 4) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            if (iterations <= 0 || iterations > MAX_ITERATIONS) {
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(rawPassword, salt, iterations);
            // 恒定时间比较
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * PBKDF2 密钥派生。
     */
    private static byte[] pbkdf2(String rawPassword, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 加密失败", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * 计算字符串的 MD5，返回 32 位小写十六进制（仅用于兼容历史密码）。
     */
    private static String md5Hex(String text) {
        try {
            byte[] bytes = MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8));
            char[] chars = new char[bytes.length * 2];
            for (int i = 0; i < bytes.length; i++) {
                int b = bytes[i] & 0xFF;
                chars[i * 2] = HEX_CHARS[b >>> 4];
                chars[i * 2 + 1] = HEX_CHARS[b & 0x0F];
            }
            return new String(chars);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 加密算法不可用", e);
        }
    }

    /**
     * 恒定时间比较，避免通过比较耗时推测密码。
     */
    private static boolean slowEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        int diff = x.length ^ y.length;
        for (int i = 0; i < x.length && i < y.length; i++) {
            diff |= x[i] ^ y[i];
        }
        return diff == 0;
    }
}
