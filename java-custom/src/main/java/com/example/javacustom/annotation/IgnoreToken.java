package com.example.javacustom.annotation;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 免登录注解。
 * <p>
 * 标注在 Controller 类或接口方法上，该接口将跳过 {@code JwtInterceptor} 的 token 拦截校验。
 * 类上标注表示整个 Controller 下所有接口都免登录，方法上标注表示仅该方法免登录。
 *
 * <pre>
 * &#64;IgnoreToken
 * &#64;PostMapping("/login")
 * public ApiResponse&lt;LoginResponse&gt; login(...) { ... }
 * </pre>
 */
@Documented
@Inherited
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@SecurityRequirements
public @interface IgnoreToken {
}
