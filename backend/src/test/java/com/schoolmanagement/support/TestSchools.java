package com.schoolmanagement.support;

import com.schoolmanagement.shared.domain.UuidV7;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

/** Inserts minimal school rows directly (the core module's onboarding use case arrives in Phase 1). */
public final class TestSchools {

    private TestSchools() {
    }

    public static UUID create(JdbcTemplate jdbc, String name) {
        UUID id = UuidV7.generate();
        String code = "T" + id.toString().substring(24).toUpperCase();
        jdbc.update("INSERT INTO core.schools (school_id, school_code, school_name) VALUES (?, ?, ?)", id, code, name);
        return id;
    }
}
