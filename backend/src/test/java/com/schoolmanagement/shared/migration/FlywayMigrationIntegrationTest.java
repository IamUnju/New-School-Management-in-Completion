package com.schoolmanagement.shared.migration;

import com.schoolmanagement.support.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** All migrations apply cleanly and every module schema exists (JPA validation runs on startup). */
@IntegrationTest
class FlywayMigrationIntegrationTest {

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void appliesAllMigrations() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("25");
    }

    @Test
    void createsOneSchemaPerModule() {
        List<String> schemas = jdbc.queryForList(
                "SELECT schema_name FROM information_schema.schemata", String.class);
        assertThat(schemas).contains("core", "identity", "hr", "students", "academics", "examinations", "finance",
                "payroll", "timetable", "events", "accounting", "communications", "audit", "reporting");
    }

    @Test
    void createsSupportTables() {
        assertThat(jdbc.queryForObject("SELECT to_regclass('core.number_sequences') IS NOT NULL", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT to_regclass('public.event_publication') IS NOT NULL", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT to_regclass('reporting.v_invoice_balances') IS NOT NULL", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT to_regclass('finance.v_student_balances') IS NOT NULL", Boolean.class)).isTrue();
    }
}
