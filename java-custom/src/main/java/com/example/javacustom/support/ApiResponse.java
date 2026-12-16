package com.example.javacustom.support;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 API 响应包装类。
 *
 * @param <T> 业务数据类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {

    /** 成功状态码 */
    public static final int CODE_SUCCESS = 200;

    /** 参数错误 */
    public static final int CODE_BAD_REQUEST = 400;

    /** 未认证 */
    public static final int CODE_UNAUTHORIZED = 401;

    /** 无权限 */
    public static final int CODE_FORBIDDEN = 403;

    /** 资源不存在 */
    public static final int CODE_NOT_FOUND = 404;

    /** 请求过于频繁（登录失败次数过多被锁定等） */
    public static final int CODE_TOO_MANY_REQUESTS = 429;

    /** 服务器内部错误 */
    public static final int CODE_ERROR = 500;

    /** 默认成功提示 */
    public static final String MSG_SUCCESS = "success";

    /** 状态码 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 业务数据 */
    private T data;

    /** 异常信息：仅失败时填充，便于定位问题；成功时为 null */
    private String info;

    /**
     * 成功/失败响应（不含异常信息），保持原有构造方式可用。
     *
     * @param code    状态码
     * @param message 提示信息
     * @param data    业务数据，可为 null
     */
    public ApiResponse(int code, String message, T data) {
        this(code, message, data, null);
    }

    /**
     * 是否请求成功。
     *
     * @return true 表示成功
     */
    public boolean isSuccess() {
        return this.code == CODE_SUCCESS;
    }

    /**
     * 成功响应（无数据）。
     *
     * @param <T> 数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> success() {
        return success(null);
    }

    /**
     * 成功响应（带数据）。
     *
     * @param data 业务数据，可为 null
     * @param <T>  数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(CODE_SUCCESS, MSG_SUCCESS, data);
    }

    /**
     * 成功响应（自定义提示信息，带数据）。
     *
     * @param message 提示信息
     * @param data    业务数据，可为 null
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(CODE_SUCCESS, message, data);
    }

    /**
     * 失败响应（默认 500，无数据）。
     *
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> error(String message) {
        return error(CODE_ERROR, message);
    }

    /**
     * 失败响应（自定义状态码，无数据）。
     *
     * @param code    状态码
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> error(int code, String message) {
        return error(code, message, null);
    }

    /**
     * 失败响应（自定义状态码，带数据）。
     *
     * @param code    状态码
     * @param message 错误提示
     * @param data    附加数据，可为 null
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> error(int code, String message, T data) {
        return new ApiResponse<>(code, message, data);
    }

    /**
     * 失败响应（携带异常信息，供前端 / 开发排查问题）。
     *
     * @param code    状态码
     * @param message 错误提示（给用户看的简短文案）
     * @param info    异常详细信息（异常类型、根因、请求路径、堆栈等）
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> errorWithInfo(int code, String message, String info) {
        return new ApiResponse<>(code, message, null, info);
    }

    /**
     * 参数错误响应。
     *
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> badRequest(String message) {
        return error(CODE_BAD_REQUEST, message);
    }

    /**
     * 未认证响应。
     *
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> unauthorized(String message) {
        return error(CODE_UNAUTHORIZED, message);
    }

    /**
     * 无权限响应。
     *
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> forbidden(String message) {
        return error(CODE_FORBIDDEN, message);
    }

    /**
     * 资源不存在响应。
     *
     * @param message 错误提示
     * @param <T>     数据类型
     * @return ApiResponse
     */
    public static <T> ApiResponse<T> notFound(String message) {
        return error(CODE_NOT_FOUND, message);
    }
}
