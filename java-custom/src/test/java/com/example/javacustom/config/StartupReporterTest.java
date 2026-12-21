package com.example.javacustom.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class StartupReporterTest {
    private final RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
    private final RedisConnection redis = mock(RedisConnection.class);

    private SpringApplication application(boolean valid) throws SQLException {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.isValid(3)).thenReturn(valid);
        SpringApplication app = new SpringApplication(StartupReporter.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.addInitializers(ctx -> {
            ctx.getBeanFactory().registerSingleton("dataSource", source);
            ctx.getBeanFactory().registerSingleton("redisConnectionFactory", factory);
        });
        return app;
    }

    @Test
    void reportsConnectionBeforeReady(CapturedOutput output) throws SQLException {
        when(factory.getConnection()).thenReturn(redis);
        when(redis.ping()).thenReturn("PONG");
        try (var context = application(true).run()) {
            await().until(() -> output.getOut().contains("应用启动成功"));
            assertThat(output.getOut()).containsSubsequence(":: Spring Boot ::", "数据库连接成功", "Redis 连接成功", "应用启动成功");
        }
    }

    @Test
    void redisUnavailableWarnsWithoutBlockingStartup(CapturedOutput output) throws SQLException {
        when(factory.getConnection()).thenThrow(new RedisConnectionFailureException("offline"));
        try (var context = application(true).run()) {
            await().until(() -> output.getOut().contains("应用启动成功"));
            assertThat(output.getOut()).containsSubsequence("Redis 连接失败", "应用启动成功")
                    .doesNotContain("Redis 连接成功");
        }
    }

    @Test
    void unexpectedReplyDoesNotReportSuccess(CapturedOutput output) throws SQLException {
        when(factory.getConnection()).thenReturn(redis);
        when(redis.ping()).thenReturn("unexpected");
        try (var context = application(true).run()) {
            await().until(() -> output.getOut().contains("应用启动成功"));
            assertThat(output.getOut()).contains("未收到 PONG").doesNotContain("Redis 连接成功");
        }
    }

    @Test
    void invalidConnectionNeverReportsSuccess(CapturedOutput output) {
        assertThatThrownBy(() -> application(false).run()).hasRootCauseMessage("数据库连接验证失败");
        assertThat(output.getAll()).doesNotContain("数据库连接成功", "应用启动成功");
    }
}
