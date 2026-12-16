package com.example.javacustom.support;

import lombok.Getter;

/**
 * 业务异常，由 Service 抛出，Web 层统一转换为 ApiResponse。
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 业务状态码，对应 ApiResponse 中的 code */
    private final int code;

    public BusinessException(String message) {
        this(ApiResponse.CODE_ERROR, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
