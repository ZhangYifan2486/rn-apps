package com.example.javacustom.config;

import com.example.javacustom.interceptor.JwtInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Web MVC 配置：
 * <ul>
 *     <li>注册登录拦截器；</li>
 *     <li>把 java-custom 模块下的 public 注册为静态资源（/public/**）；</li>
 *     <li>注册请求日志过滤器，日志写入 java-custom/public/requestLog/yyyy-MM-dd.log。</li>
 * </ul>
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    /** 静态资源根目录：始终为 java-custom 模块下的 public，避免受启动工作目录影响 */
    private static final Path PUBLIC_DIR = resolveModuleDir().resolve("public");

    /**
     * 解析 java-custom 模块根目录：若启动工作目录为仓库根目录（其下存在 java-custom 目录），
     * 自动定位到 java-custom；否则视为已在 java-custom 目录下。
     */
    public static Path resolveModuleDir() {
        Path userDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path moduleDir = userDir.resolve("java-custom");
        return Files.isDirectory(moduleDir) ? moduleDir : userDir;
    }

    /**
     * 公共静态资源目录（java-custom/public）。
     */
    public static Path resolvePublicDir() {
        return PUBLIC_DIR;
    }

    private final JwtInterceptor jwtInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/**")
                // 需要免登录的接口请在 Controller 类或方法上标注 @IgnoreToken
                .excludePathPatterns(
                        // 静态资源（public 目录，含请求日志文件）
                        "/public/**",
                        // 接口文档相关（Swagger UI / OpenAPI）
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**",
                        "/webjars/**",
                        // 错误页面
                        "/error",
                        "/favicon.ico"
                );
    }

    /**
     * 注册 public 目录为静态资源，浏览器可通过 /public/** 访问。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/public/**")
                .addResourceLocations(PUBLIC_DIR.toUri().toString());
    }

    /**
     * 请求日志过滤器：记录接口路径、请求头、请求体、响应状态、响应体与耗时。
     */
    @Bean
    public FilterRegistrationBean<RequestLogFilter> requestLogFilterRegistration() {
        FilterRegistrationBean<RequestLogFilter> registration =
                new FilterRegistrationBean<>(new RequestLogFilter(PUBLIC_DIR.resolve("requestLog")));
        registration.setName("requestLogFilter");
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
