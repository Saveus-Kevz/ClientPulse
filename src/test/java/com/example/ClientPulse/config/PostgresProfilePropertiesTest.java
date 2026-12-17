package com.example.ClientPulse.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresProfilePropertiesTest {

    @Test
    void postgresProfileDefinesConnectionWithoutCommittedPassword() throws IOException {
        Properties properties = load("application-postgres.properties");

        assertThat(properties.getProperty("spring.datasource.url"))
                .isEqualTo("${DB_URL:jdbc:postgresql://localhost:5432/clientpulse}");
        assertThat(properties.getProperty("spring.datasource.driver-class-name"))
                .isEqualTo("org.postgresql.Driver");
        assertThat(properties.getProperty("spring.datasource.username"))
                .isEqualTo("${DB_USERNAME:postgres}");
        assertThat(properties.getProperty("spring.datasource.password"))
                .isEqualTo("${DB_PASSWORD:}");
    }

    @Test
    void postgresProfileUsesHibernateValidateFlywayMigrationsAndNoH2Console() throws IOException {
        Properties properties = load("application-postgres.properties");

        assertThat(properties.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(properties.getProperty("spring.flyway.locations"))
                .isEqualTo("classpath:db/postgres");
        assertThat(properties.getProperty("spring.h2.console.enabled")).isEqualTo("false");
        assertThat(properties.getProperty("spring.jpa.open-in-view")).isEqualTo("false");
    }

    @Test
    void devAndTestProfilesRemainOnH2() throws IOException {
        assertThat(load("application-dev.properties").getProperty("spring.datasource.url"))
                .startsWith("jdbc:h2:mem:clientpulse");
        assertThat(load("application-test.properties").getProperty("spring.datasource.url"))
                .startsWith("jdbc:h2:mem:testdb");
    }

    private Properties load(String resource) throws IOException {
        Properties properties = new Properties();
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(stream).as("classpath resource %s", resource).isNotNull();
            properties.load(stream);
        }
        return properties;
    }
}
