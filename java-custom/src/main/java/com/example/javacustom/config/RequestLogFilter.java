package com.example.javacustom.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 请求日志过滤器。
 * <p>
 * 记录每个 HTTP 接口的接口路径、请求头、请求体、响应状态、响应体与耗时，
 * 按天写入 {@code java-custom/public/requestLog/yyyy-MM-dd.log}。
 * <p>
 * 说明：
 * <ul>
 *     <li>请求/响应体通过 {@link ContentCachingRequestWrapper} /
 *     {@link ContentCachingResponseWrapper} 缓存，超过上限的请求体不再缓存；</li>
 *     <li>使用响应包装器后<b>必须</b>调用 {@code copyBodyToResponse()}，否则客户端拿不到响应内容；</li>
 *     <li>为避免泄漏敏感信息，Authorization 请求头与请求体中的密码字段会做脱敏。</li>
 * </ul>
 */
public class RequestLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLogFilter.class);

    /** 日志文件名日期格式 */
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 日志条目时间格式 */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /** 单次请求最多缓存的字节数，超过部分不落日志，避免大文件占满内存 */
    private static final int MAX_CACHE_BYTES = 1024 * 1024;

    /** 不记录日志的路径前缀（静态资源、接口文档及包含敏感财产数据的接口） */
    private static final Set<String> SKIP_PREFIXES = Set.of(
            "/public/", "/swagger-ui.html", "/swagger-ui/", "/v3/api-docs", "/webjars/", "/favicon.ico",
            "/api/property/", "/api/visitor", "/api/visit-form",
            // WebSocket 握手不能包装响应（会破坏 101 协议升级），且 URL 上携带 token 不应落日志
            "/ws/", "/ws");

    /** 需要脱敏的请求头 */
    private static final String HEADER_AUTHORIZATION = "authorization";

    /** 请求体中的密码字段，命中后把值替换为 *** */
    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("(\"(?:password|oldPassword|newPassword)\"\\s*:\\s*\")([^\"]*)(\")");

    /** 日志目录 */
    private final Path logDir;

    public RequestLogFilter(Path logDir) {
        this.logDir = logDir;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 静态资源等直接放行，不做包装，避免缓存大文件
        if (shouldSkip(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        ContentCachingRequestWrapper requestWrapper =
                new ContentCachingRequestWrapper(request, MAX_CACHE_BYTES);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

        long start = System.currentTimeMillis();
        try {
            filterChain.doFilter(requestWrapper, responseWrapper);
        } finally {
            long cost = System.currentTimeMillis() - start;
            try {
                writeLog(requestWrapper, responseWrapper, cost);
            } catch (Exception e) {
                log.warn("写入请求日志失败: {}", e.getMessage());
            } finally {
                // 必须把缓存的响应体写回真正的响应，否则客户端收到的响应体为空
                responseWrapper.copyBodyToResponse();
            }
        }
    }

    /**
     * 判断当前请求是否跳过日志记录。
     */
    private boolean shouldSkip(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return true;
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        return SKIP_PREFIXES.stream().anyMatch(uri::startsWith);
    }

    /**
     * 组装并追加写入当天的日志文件。
     */
    private void writeLog(ContentCachingRequestWrapper request,
                          ContentCachingResponseWrapper response,
                          long cost) throws IOException {
        LocalDateTime now = LocalDateTime.now();
        String entry = "\n"
                + "==================== " + TIME.format(now) + " ====================\n"
                + "[接口路径] " + request.getMethod() + " " + request.getRequestURI() + buildQueryString(request) + "\n"
                + "[请求头] " + buildHeaders(request) + "\n"
                + "[请求体] " + buildBody(request.getContentAsByteArray(), request.getContentType()) + "\n"
                + "[响应状态] " + response.getStatus() + "\n"
                + "[响应体] " + buildBody(response.getContentAsByteArray(), response.getContentType()) + "\n"
                + "[耗时] " + cost + " ms\n";

        Files.createDirectories(logDir);
        Path file = logDir.resolve(FILE_DATE.format(LocalDate.now()) + ".log");
        Files.writeString(file, entry, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /**
     * 拼接查询串。
     */
    private String buildQueryString(HttpServletRequest request) {
        String query = request.getQueryString();
        return (query == null || query.isBlank()) ? "" : "?" + query;
    }

    /**
     * 组装请求头，Authorization 做脱敏。
     */
    private String buildHeaders(HttpServletRequest request) {
        Map<String, String> headers = new LinkedHashMap<>();
        Enumeration<String> names = request.getHeaderNames();
        if (names != null) {
            for (String name : Collections.list(names)) {
                String value = request.getHeader(name);
                headers.put(name, HEADER_AUTHORIZATION.equalsIgnoreCase(name) ? maskToken(value) : value);
            }
        }
        return headers.toString();
    }

    /**
     * 脱敏 token。
     */
    private String maskToken(String value) {
        if (value == null) {
            return null;
        }
        return value.regionMatches(true, 0, "Bearer ", 0, 7) ? "Bearer ***" : "***";
    }

    /**
     * 字节内容转字符串；非文本内容只记录长度，密码字段做脱敏。
     */
    private String buildBody(byte[] content, String contentType) {
        if (content == null || content.length == 0) {
            return "(空)";
        }
        if (contentType != null && !isTextContent(contentType)) {
            return "(非文本内容，长度 " + content.length + " 字节)";
        }
        String text = new String(content, StandardCharsets.UTF_8);
        return PASSWORD_PATTERN.matcher(text).replaceAll("$1***$3");
    }

    /**
     * 是否为可读文本内容。
     */
    private boolean isTextContent(String contentType) {
        String lower = contentType.toLowerCase();
        return lower.contains("json") || lower.contains("text") || lower.contains("xml")
                || lower.contains("x-www-form-urlencoded");
    }
}
