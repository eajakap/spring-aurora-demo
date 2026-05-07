package com.example.aurora.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aurora")
public record AuroraProperties(
        String host,
        int port,
        String database,
        String username,
        String password,
        String region,
        boolean iamAuth,
        Pool pool
) {
    public record Pool(
            int maximumPoolSize,
            int minimumIdle,
            long connectionTimeout,
            long idleTimeout,
            long maxLifetime
    ) {}
}
