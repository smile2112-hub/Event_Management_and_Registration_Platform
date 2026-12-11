package com.addon.eventplatform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DatabaseConfigurationTest {
    @Test
    void convertsRenderPostgresUrlAndDecodesCredentials() {
        DatabaseConfiguration.ConnectionDetails details = DatabaseConfiguration.parsePostgresUrl(
            "postgresql://event-user:p%40ss%2Bword@db.example.com:5433/events"
                + "?sslmode=require&channel_binding=require",
            "", "");

        assertEquals("jdbc:postgresql://db.example.com:5433/events"
            + "?sslmode=require&channelBinding=require", details.jdbcUrl);
        assertEquals("event-user", details.username);
        assertEquals("p@ss+word", details.password);
    }

    @Test
    void allowsExplicitCredentialsToOverrideUrlCredentials() {
        DatabaseConfiguration.ConnectionDetails details = DatabaseConfiguration.parsePostgresUrl(
            "postgres://url-user:url-password@db.example.com/events", "configured-user", "configured-password");

        assertEquals("configured-user", details.username);
        assertEquals("configured-password", details.password);
    }

    @Test
    void rejectsUnsupportedAndIncompletePostgresUrls() {
        assertThrows(IllegalArgumentException.class,
            () -> DatabaseConfiguration.parsePostgresUrl("mysql://db.example.com/events", "", ""));
        assertThrows(IllegalArgumentException.class,
            () -> DatabaseConfiguration.parsePostgresUrl("postgresql:///events", "", ""));
        assertThrows(IllegalArgumentException.class,
            () -> DatabaseConfiguration.parsePostgresUrl("postgresql://db.example.com/events", "", ""));
    }
}
