package com.example.javacustom.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * HTTP 客户端配置，主要用于调用微信 code2session 接口。
 */
@Configuration
@RequiredArgsConstructor
public class RestTemplateConfig {

    private final WechatProperties wechatProperties;

    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(wechatProperties.getConnectTimeout()));
        factory.setReadTimeout(Duration.ofMillis(wechatProperties.getReadTimeout()));

        RestTemplate restTemplate = new RestTemplate(factory);
        // 微信返回 JSON，显式指定 UTF-8 避免中文乱码
        restTemplate.getMessageConverters().add(0, new StringHttpMessageConverter(StandardCharsets.UTF_8));
        return restTemplate;
    }
}
