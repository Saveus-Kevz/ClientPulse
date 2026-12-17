package com.example.ClientPulse.config;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresMigrationScriptTest {

    private static final String SCRIPT = "db/postgres/V1__init.sql";

    @Test
    void baselineMigrationCreatesUsersAndCustomers() throws Exception {
        String sql = readScript().toLowerCase();

        assertThat(sql).contains("create table users");
        assertThat(sql).contains("create table customers");
    }

    @Test
    void baselineMigrationHasUniqueEmailConstraints() throws Exception {
        String sql = readScript().toLowerCase();

        assertThat(sql).contains("unique (email)");
        assertThat(countOccurrences(sql, "unique (email)")).isEqualTo(2);
    }

    @Test
    void baselineMigrationUsesTimestampWithTimeZoneColumns() throws Exception {
        String sql = readScript().toLowerCase();

        assertThat(countOccurrences(sql, "timestamp(6) with time zone"))
                .isEqualTo(3);
    }

    @Test
    void baselineMigrationDefinesExpectedColumns() throws Exception {
        String sql = readScript().toLowerCase();

        assertThat(sql).contains("password_hash varchar(100) not null");
        assertThat(sql).contains("role varchar(16) not null");
        assertThat(sql).contains("name varchar(120) not null");
        assertThat(sql).contains("phone varchar(30)");
        assertThat(sql).contains("notes varchar(2000)");
        assertThat(sql).contains("email varchar(255)");
    }

    private static String readScript() throws Exception {
        try (InputStream input = PostgresMigrationScriptTest.class
                .getClassLoader().getResourceAsStream(SCRIPT)) {
            assertThat(input).as("resource " + SCRIPT).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = text.indexOf(needle);
        while (index >= 0) {
            count++;
            index = text.indexOf(needle, index + needle.length());
        }
        return count;
    }
}
