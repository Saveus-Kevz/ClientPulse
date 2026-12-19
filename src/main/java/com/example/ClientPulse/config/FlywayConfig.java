package com.example.ClientPulse.config;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Flyway ships with the application classpath so the PostgreSQL profile can
 * migrate on startup. All other profiles (dev and test) run against H2 with
 * Hibernate creating the schema, so they intentionally skip migration.
 */
@Configuration
public class FlywayConfig {

    @Bean
    @Profile("!postgres")
    public FlywayMigrationStrategy noOpMigrationStrategy() {
        return flyway -> { };
    }
}
