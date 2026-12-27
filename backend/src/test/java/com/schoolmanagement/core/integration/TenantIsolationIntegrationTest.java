package com.schoolmanagement.core.integration;

import com.schoolmanagement.core.domain.model.Stream;
import com.schoolmanagement.core.domain.repository.StreamRepository;
import com.schoolmanagement.shared.security.tenant.MissingTenantException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.support.IntegrationTest;
import com.schoolmanagement.support.TestSchools;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Proves the auto-enabled Hibernate tenant filter: one school can never read another school's rows. */
@IntegrationTest
class TenantIsolationIntegrationTest {

    @Autowired
    StreamRepository streams;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void queriesAndLoadByIdAreRestrictedToTheCurrentSchool() {
        UUID schoolA = TestSchools.create(jdbc, "School A");
        UUID schoolB = TestSchools.create(jdbc, "School B");

        UUID streamA = TenantContext.callAsSchool(schoolA, () -> streams.save(new Stream("Blue", "BLUE")).getId());
        TenantContext.callAsSchool(schoolB, () -> streams.save(new Stream("Green", "GREEN")).getId());

        TenantContext.runAsSchool(schoolA, () -> {
            assertThat(streams.findAll()).extracting(Stream::getName).containsExactly("Blue");
            assertThat(streams.findById(streamA)).isPresent();
        });
        TenantContext.runAsSchool(schoolB, () -> {
            assertThat(streams.findAll()).extracting(Stream::getName).containsExactly("Green");
            assertThat(streams.findById(streamA)).as("load by id of another school's row").isEmpty();
            assertThat(streams.count()).isEqualTo(1);
        });
    }

    @Test
    void stampsSchoolFromContextOnInsert() {
        UUID school = TestSchools.create(jdbc, "School C");
        Stream saved = TenantContext.callAsSchool(school, () -> streams.save(new Stream("Red", "RED")));
        UUID stored = jdbc.queryForObject("SELECT school_id FROM core.streams WHERE stream_id = ?", UUID.class, saved.getId());
        assertThat(stored).isEqualTo(school);
    }

    @Test
    void withoutSchoolNothingIsVisibleAndNothingCanBeWritten() {
        UUID school = TestSchools.create(jdbc, "School D");
        TenantContext.runAsSchool(school, () -> streams.save(new Stream("Yellow", "YELLOW")));

        assertThat(streams.findAll()).isEmpty();
        assertThatThrownBy(() -> streams.saveAndFlush(new Stream("Orphan", "ORPHAN")))
                .hasRootCauseInstanceOf(MissingTenantException.class);
    }
}
