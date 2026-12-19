package com.example.ClientPulse.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class FlywayConfigTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private DataSource dataSource;

    @Test
    void flywayAutoConfigurationLoadsOutsidePostgresProfile() {
        assertThat(context.getBean(Flyway.class)).isNotNull();
        assertThat(context.getBean(FlywayMigrationStrategy.class)).isNotNull();
    }

    @Test
    void testProfileDoesNotRunFlywayMigrations() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (ResultSet tables = metaData.getTables(null, null, "%", new String[]{"TABLE"})) {
                boolean historyExists = false;
                while (tables.next()) {
                    if ("flyway_schema_history".equalsIgnoreCase(tables.getString("TABLE_NAME"))) {
                        historyExists = true;
                    }
                }
                assertThat(historyExists)
                        .as("Flyway history table should not be created on H2")
                        .isFalse();
            }
        }
    }
}
