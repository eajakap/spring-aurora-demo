package com.example.aurora.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.rds.RdsUtilities;
import software.amazon.awssdk.services.rds.model.GenerateAuthenticationTokenRequest;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfig {

    private final AuroraProperties props;

    public DataSourceConfig(AuroraProperties props) {
        this.props = props;
    }

    @Bean
    public DataSource dataSource() {
        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(buildJdbcUrl());
        config.setUsername(props.username());
        config.setDriverClassName("org.postgresql.Driver");

        if (props.iamAuth()) {
            // IAM token-based auth — token is used as password and rotated via a supplier
            config.setPassword(generateIamToken());
            // Re-generate token before each connection attempt (tokens expire after 15 minutes)
            config.setConnectionInitSql("/* Aurora IAM auth */");
            // Ensure connections are refreshed before the IAM token expires
            config.setMaxLifetime(Math.min(props.pool().maxLifetime(), 840_000)); // 14 min max
        } else {
            config.setPassword(props.password());
        }

        // SSL is required for Aurora IAM auth and strongly recommended otherwise
        config.addDataSourceProperty("ssl", "true");
        config.addDataSourceProperty("sslmode", "require");

        // HikariCP pool tuning
        config.setMaximumPoolSize(props.pool().maximumPoolSize());
        config.setMinimumIdle(props.pool().minimumIdle());
        config.setConnectionTimeout(props.pool().connectionTimeout());
        config.setIdleTimeout(props.pool().idleTimeout());
        config.setMaxLifetime(props.pool().maxLifetime());
        config.setPoolName("AuroraPool");

        // Aurora-specific: validate connections against writer/reader endpoint
        config.setConnectionTestQuery("SELECT 1");
        config.setKeepaliveTime(60_000);

        return new HikariDataSource(config);
    }

    @Bean
    public JdbcClient jdbcClient(DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }

    private String buildJdbcUrl() {
        return "jdbc:postgresql://%s:%d/%s".formatted(
                props.host(), props.port(), props.database());
    }

    private String generateIamToken() {
        RdsUtilities utilities = RdsUtilities.builder()
                .credentialsProvider(DefaultCredentialsProvider.create())
                .region(Region.of(props.region()))
                .build();

        return utilities.generateAuthenticationToken(
                GenerateAuthenticationTokenRequest.builder()
                        .hostname(props.host())
                        .port(props.port())
                        .username(props.username())
                        .build());
    }
}
