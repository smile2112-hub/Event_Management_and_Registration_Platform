package com.addon.eventplatform.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriUtils;
import javax.sql.DataSource;

/**
 * Builds a PostgreSQL datasource from a hosted connection URL or a standard JDBC URL.
 */
@Configuration
public class DatabaseConfiguration {
    /**
     * Builds the connection pool selected by DATABASE_URL.
     * Accepts JDBC URLs directly and translates hosted postgres:// URLs for production providers.
     */
    @Bean
    @Primary
    @ConditionalOnProperty(name = "DATABASE_URL")
    public DataSource configuredDataSource(
        org.springframework.core.env.Environment environment) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        String username = environment.getProperty("DATABASE_USERNAME", "");
        String password = environment.getProperty("DATABASE_PASSWORD", "");

        if (databaseUrl.startsWith("jdbc:")) {
            DataSourceBuilder<?> builder = DataSourceBuilder.create()
                .type(HikariDataSource.class)
                .url(databaseUrl)
                .username(username)
                .password(password);
            if (databaseUrl.startsWith("jdbc:postgresql:")) {
                builder.driverClassName("org.postgresql.Driver");
            } else if (databaseUrl.startsWith("jdbc:h2:")) {
                builder.driverClassName("org.h2.Driver");
            }
            return builder.build();
        }

        ConnectionDetails details = parsePostgresUrl(databaseUrl, username, password);
        return DataSourceBuilder.create()
            .type(HikariDataSource.class)
            .driverClassName("org.postgresql.Driver")
            .url(details.jdbcUrl)
            .username(details.username)
            .password(details.password)
            .build();
    }

    /**
     * Parses a provider-style PostgreSQL URL and separates its connection credentials.
     * Explicit username/password settings take precedence over values embedded in the URL.
     */
    static ConnectionDetails parsePostgresUrl(String databaseUrl, String username, String password) {
        URI uri;
        try {
            uri = URI.create(databaseUrl);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("DATABASE_URL is not a valid PostgreSQL URL", exception);
        }

        String scheme = uri.getScheme();
        if (!"postgres".equalsIgnoreCase(scheme) && !"postgresql".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("DATABASE_URL must use postgres://, postgresql://, or jdbc:");
        }
        if (!StringUtils.hasText(uri.getHost()) || !StringUtils.hasText(uri.getRawPath())
            || "/".equals(uri.getRawPath())) {
            throw new IllegalArgumentException("DATABASE_URL must include a PostgreSQL host and database name");
        }

        String resolvedUsername = username;
        String resolvedPassword = password;
        if (uri.getRawUserInfo() != null) {
            String[] credentials = uri.getRawUserInfo().split(":", 2);
            if (!StringUtils.hasText(resolvedUsername) && credentials.length > 0) {
                resolvedUsername = decode(credentials[0]);
            }
            if (!StringUtils.hasText(resolvedPassword) && credentials.length > 1) {
                resolvedPassword = decode(credentials[1]);
            }
        }
        if (!StringUtils.hasText(resolvedUsername)) {
            throw new IllegalArgumentException("DATABASE_URL must provide a PostgreSQL username");
        }

        String host = uri.getHost();
        if (host.indexOf(':') >= 0) {
            host = "[" + host + "]";
        }
        int port = uri.getPort() < 0 ? 5432 : uri.getPort();
        String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + uri.getRawPath();
        if (uri.getRawQuery() != null) {
            jdbcUrl += "?" + normalizeQuery(uri.getRawQuery());
        }
        return new ConnectionDetails(jdbcUrl, resolvedUsername, resolvedPassword);
    }

    /** Converts provider query option names to the spelling expected by pgJDBC. */
    private static String normalizeQuery(String query) {
        StringBuilder normalized = new StringBuilder();
        for (String parameter : query.split("&", -1)) {
            if (normalized.length() > 0) {
                normalized.append('&');
            }
            int separator = parameter.indexOf('=');
            String name = separator < 0 ? parameter : parameter.substring(0, separator);
            if ("channel_binding".equals(name)) {
                normalized.append("channelBinding");
            } else {
                normalized.append(name);
            }
            if (separator >= 0) {
                normalized.append(parameter.substring(separator));
            }
        }
        return normalized.toString();
    }

    /** Decodes URL-escaped username and password characters. */
    private static String decode(String value) {
        return UriUtils.decode(value, StandardCharsets.UTF_8.name());
    }

    static final class ConnectionDetails {
        final String jdbcUrl;
        final String username;
        final String password;

        ConnectionDetails(String jdbcUrl, String username, String password) {
            this.jdbcUrl = jdbcUrl;
            this.username = username;
            this.password = password;
        }
    }
}
