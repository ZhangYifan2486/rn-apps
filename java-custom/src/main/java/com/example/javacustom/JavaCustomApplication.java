package com.example.javacustom;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@MapperScan("com.example.javacustom.mapper")
public class JavaCustomApplication {

    public static void main(String[] args) {
        SpringApplication.run(JavaCustomApplication.class, args);
    }
}
