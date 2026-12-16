package com.example.javacustom.support;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 全局异常处理器，将异常统一包装为 ApiResponse 返回。
 * <p>
 * 约定：{@code message} 是给用户看的简短文案，{@code info} 是给前端 / 开发排查用的异常详情。
 * <p>
 * HTTP 状态码与响应体中的 {@code code} 保持一致，不再出现"HTTP 200 + body 500"的割裂。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 异常响应中是否附带堆栈信息，开发排查方便，生产环境建议置为 false */
    @Value("${app.exception.include-stacktrace:true}")
    private boolean includeStacktrace;

    /**
     * 业务异常：按异常携带的状态码与提示返回。
     * 业务异常是预期内的流程分支，只回传异常类型与提示，不附带堆栈。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e,
                                                                    HttpServletRequest request) {
        log.warn("业务异常 | {} {} | {}: {}", request.getMethod(), request.getRequestURI(),
                e.getClass().getSimpleName(), e.getMessage());
        return buildResponse(e.getCode(),
                ApiResponse.errorWithInfo(e.getCode(), e.getMessage(), buildSimpleInfo(e, request)));
    }

    /**
     * 参数校验失败：返回第一条校验错误提示。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValidException(MethodArgumentNotValidException e,
                                                                                  HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ":" + error.getDefaultMessage())
                .findFirst()
                .orElse("请求参数错误");
        log.warn("参数校验失败 | {} {} | {}", request.getMethod(), request.getRequestURI(), message);
        return buildResponse(ApiResponse.CODE_BAD_REQUEST,
                ApiResponse.errorWithInfo(ApiResponse.CODE_BAD_REQUEST, message, buildInfo(e, request)));
    }

    /**
     * 兜底异常：统一返回 500。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e, HttpServletRequest request) {
        log.error("系统异常 | {} {}", request.getMethod(), request.getRequestURI(), e);
        return buildResponse(ApiResponse.CODE_ERROR,
                ApiResponse.errorWithInfo(ApiResponse.CODE_ERROR, "系统繁忙，请稍后重试", buildInfo(e, request)));
    }

    /**
     * 构造异常响应：把业务 code 同时作为 HTTP 状态码。
     * <p>
     * 非标准 HTTP 状态码（如自定义业务码）无法作为 HTTP 状态返回，统一回退为 500。
     *
     * @param code 业务状态码
     * @param body 响应体
     * @return 带 HTTP 状态码的响应
     */
    private ResponseEntity<ApiResponse<Void>> buildResponse(int code, ApiResponse<Void> body) {
        HttpStatus status = HttpStatus.resolve(code);
        return ResponseEntity.status(status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status).body(body);
    }

    /**
     * 构建简要异常信息（异常类型 + 提示 + 请求地址）。
     */
    private String buildSimpleInfo(Throwable e, HttpServletRequest request) {
        return "异常: " + e.getClass().getName()
                + "\n提示: " + e.getMessage()
                + "\n请求: " + request.getMethod() + " " + request.getRequestURI()
                + buildQueryString(request);
    }

    /**
     * 构建详细异常信息（异常类型 + 提示 + 根因 + 请求地址 + 可选堆栈）。
     */
    private String buildInfo(Throwable e, HttpServletRequest request) {
        StringBuilder info = new StringBuilder(buildSimpleInfo(e, request));
        Throwable rootCause = rootCause(e);
        if (rootCause != e) {
            info.append("\n根因: ").append(rootCause.getClass().getName())
                    .append(": ").append(rootCause.getMessage());
        }
        if (includeStacktrace) {
            StringWriter writer = new StringWriter();
            e.printStackTrace(new PrintWriter(writer));
            info.append("\n堆栈: ").append(writer);
        }
        return info.toString();
    }

    /**
     * 拼上查询串（不记录请求体，避免密码等敏感信息落到响应里）。
     */
    private String buildQueryString(HttpServletRequest request) {
        String queryString = request.getQueryString();
        return StringUtils.hasText(queryString) ? "?" + queryString : "";
    }

    /**
     * 获取最底层的异常原因。
     */
    private Throwable rootCause(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }
}
