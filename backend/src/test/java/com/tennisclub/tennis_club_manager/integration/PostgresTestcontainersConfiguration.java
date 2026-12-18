package com.tennisclub.tennis_club_manager.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfiguration {

    @Bean
    @ServiceConnection
    @ConditionalOnProperty(
            name = "test.postgres.external",
            havingValue = "false",
            matchIfMissing = true
    )
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:16-alpine")
                .withDatabaseName("tennis_club_test")
                .withUsername("test")
                .withPassword("test")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../db/init/01-schema.sql"),
                        "/docker-entrypoint-initdb.d/01-schema.sql"
                );
    }
}
