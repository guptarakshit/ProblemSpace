package com.problemspace;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Gives tests their own throwaway PostgreSQL. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** @ServiceConnection points the app at this container instead of the URL in application.yml. */
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }
}
