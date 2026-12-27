package com.schoolmanagement.audit.application.port;

import com.schoolmanagement.shared.domain.UuidV7;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Writes audit rows with plain JDBC on a given connection, so it can run inside a Hibernate
 * transaction-completion callback or inside a Spring-managed transaction.
 */
public class AuditWriter {

    private static final Logger log = LoggerFactory.getLogger(AuditWriter.class);

    private static final String INSERT_LOG = """
            INSERT INTO audit.activity_logs
                (log_id, school_id, user_id, action, module_name, entity_type, entity_id, ip_address, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSERT_CHANGE = """
            INSERT INTO audit.record_changes (change_id, log_id, old_values, new_values)
            VALUES (?, ?, ?::jsonb, ?::jsonb)
            """;

    private final JsonMapper jsonMapper;

    public AuditWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public UUID write(Connection connection, AuditEntry entry) throws SQLException {
        UUID logId = UuidV7.generate();
        try (PreparedStatement statement = connection.prepareStatement(INSERT_LOG)) {
            statement.setObject(1, logId);
            statement.setObject(2, entry.schoolId(), Types.OTHER);
            statement.setObject(3, entry.userId(), Types.OTHER);
            statement.setString(4, entry.action());
            statement.setString(5, entry.moduleName());
            statement.setString(6, entry.entityType());
            statement.setObject(7, entry.entityId(), Types.OTHER);
            statement.setString(8, entry.ipAddress());
            statement.setTimestamp(9, Timestamp.from(Instant.now()));
            statement.executeUpdate();
        }
        if (entry.oldValues() != null || entry.newValues() != null) {
            try (PreparedStatement statement = connection.prepareStatement(INSERT_CHANGE)) {
                statement.setObject(1, UuidV7.generate());
                statement.setObject(2, logId);
                statement.setString(3, toJson(entry.oldValues()));
                statement.setString(4, toJson(entry.newValues()));
                statement.executeUpdate();
            }
        }
        return logId;
    }

    private String toJson(Map<String, Object> values) {
        if (values == null) {
            return null;
        }
        try {
            return jsonMapper.writeValueAsString(values);
        } catch (RuntimeException e) {
            log.warn("Audit values could not be serialised: {}", e.getMessage());
            return "{\"_error\":\"unserialisable\"}";
        }
    }
}
