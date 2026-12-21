package com.example.javacustom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Component
@RequiredArgsConstructor
@Slf4j
public class StartupReporter implements ApplicationRunner {
    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.isValid(3)) {
                throw new SQLException("数据库连接验证失败");
            }
        }
        log.info("数据库连接成功");

        try (RedisConnection redis = redisConnectionFactory.getConnection()) {
            if ("PONG".equalsIgnoreCase(redis.ping())) {
                log.info("Redis 连接成功");
            } else {
                log.warn("Redis 连接验证失败，未收到 PONG 响应");
            }
        } catch (DataAccessException ex) {
            log.warn("Redis 连接失败，请检查服务和连接配置（{}）", ex.getClass().getSimpleName());
        }
    }

    @EventListener
    public void onReady(ApplicationReadyEvent event) {
        log.info("应用启动成功，耗时 {} 毫秒", event.getTimeTaken().toMillis());
    }
}
