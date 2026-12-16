package com.example.javacustom.controller;

import com.example.javacustom.annotation.IgnoreToken;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "测试接口", description = "用于验证服务是否正常启动")
@IgnoreToken
public class TestController {

    @GetMapping("/test")
    public Map<String, String> hello() {
        return Map.of("message", "Hello from java-custom Spring Boot project");
    }
}
