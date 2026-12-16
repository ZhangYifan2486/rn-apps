package com.example.javacustom.utils;

import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;

import java.util.Locale;

/**
 * 车牌号工具类。
 * <p>
 * 统一入口收口车牌号格式：去掉所有空白字符并转大写，
 * 避免"沪A12345"与"沪a 12345"被当成两个不同车牌，导致车辆进出校验匹配不上。
 */
public final class CarPlateUtil {

    /**
     * 车牌号最大长度：普通车牌 7 位、新能源车牌 8 位，
     * 这里放宽到 16 位以兼容临时号牌、使领馆号牌等特殊写法。
     */
    private static final int MAX_LENGTH = 16;

    private CarPlateUtil() {
    }

    /**
     * 规范化车牌号。
     * <p>
     * 不做严格的车牌格式校验（军牌、临时牌等特殊号牌会被误杀），
     * 只做去空白、转大写与长度上限保护。
     *
     * @param raw 原始车牌号，可为空
     * @return 规范化后的车牌号；入参为空或全是空白时返回 null（语义为"没有车牌 / 删除车牌"）
     * @throws BusinessException 超过长度上限时抛出
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > MAX_LENGTH) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "车牌号长度不能超过 " + MAX_LENGTH + " 位");
        }
        return value;
    }
}
