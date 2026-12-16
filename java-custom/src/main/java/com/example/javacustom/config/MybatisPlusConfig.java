package com.example.javacustom.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置：注册分页插件（PaginationInnerInterceptor）。
 */
@Configuration
public class MybatisPlusConfig {

    @Value("${spring.datasource.url:}")
    private String jdbcUrl;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(resolveDbType());
        // 可选：限制单页最大条数，防止一次查询拉取全表（默认 -1 不限制）
        // pagination.setMaxLimit(500L);
        // 可选：页数超出总页数时回查第一页（默认 false 直接返回空）
        // pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }

    /**
     * 根据数据源 JDBC URL 自动识别数据库方言；识别不到时默认按 MySQL 处理。
     */
    private DbType resolveDbType() {
        DbType type = DbType.getDbType(jdbcUrl);
        return (type == null || type == DbType.OTHER) ? DbType.MYSQL : type;
    }
}
