package com.schoolmanagement.audit.application;

import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.audit.application.port.AuditContext;
import com.schoolmanagement.audit.application.port.AuditEntry;
import com.schoolmanagement.audit.application.port.AuditWriter;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuditApiImpl implements AuditApi {

    private final JdbcTemplate jdbcTemplate;
    private final AuditWriter writer;

    AuditApiImpl(JdbcTemplate jdbcTemplate, AuditWriter writer) {
        this.jdbcTemplate = jdbcTemplate;
        this.writer = writer;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void record(AuditActivity activity) {
        write(activity);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependently(AuditActivity activity) {
        write(activity);
    }

    private void write(AuditActivity activity) {
        AuditEntry entry = new AuditEntry(activity.schoolId(), activity.userId(), activity.action().name(),
                activity.moduleName(), activity.entityType(), activity.entityId(), AuditContext.clientIp(),
                activity.oldValues(), activity.newValues());
        jdbcTemplate.execute((ConnectionCallback<Object>) connection -> writer.write(connection, entry));
    }
}
