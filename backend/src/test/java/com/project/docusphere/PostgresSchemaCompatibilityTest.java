package com.project.docusphere;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies schema-postgres.sql runs cleanly in PostgreSQL compatibility mode and defines all required tables.
 */
class PostgresSchemaCompatibilityTest {

    @Test
    void postgresSchemaInitializesAllTablesCleanly() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:shc_pg_check;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("schema-postgres.sql"));
        populator.execute(ds);

        // Re-running must be idempotent (IF NOT EXISTS everywhere)
        populator.execute(ds);

        Set<String> tables = new HashSet<>();
        try (Connection conn = ds.getConnection();
             ResultSet rs = conn.getMetaData().getTables(null, "public", "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                tables.add(rs.getString("TABLE_NAME").toLowerCase());
            }
        }

        for (String expected : Set.of(
                "users", "patient_profiles", "medications", "dose_logs", "appointments",
                "medical_records", "vital_signs", "caregiver_contacts", "caregiver_alert_logs",
                "documents", "document_chunks", "medical_knowledge", "chat_sessions", "chat_messages")) {
            assertTrue(tables.contains(expected), "Missing table in schema-postgres.sql: " + expected);
        }
    }
}
