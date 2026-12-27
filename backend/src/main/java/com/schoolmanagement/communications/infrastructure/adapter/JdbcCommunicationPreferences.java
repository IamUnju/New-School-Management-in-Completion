package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.application.port.CommunicationPreferences;
import com.schoolmanagement.shared.domain.UuidV7;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** No row = allowed; a row with enabled = false turns the notification type off for that channel. */
@Component
class JdbcCommunicationPreferences implements CommunicationPreferences {

    private final JdbcTemplate jdbc;

    JdbcCommunicationPreferences(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean allows(UUID userId, String channel, String notificationType) {
        List<Boolean> rows = jdbc.queryForList("""
                select enabled from communications.communication_preferences
                where user_id = ? and channel = ? and notification_type = ?
                """, Boolean.class, userId, channel, notificationType);
        return rows.isEmpty() || Boolean.TRUE.equals(rows.get(0));
    }

    @Override
    public Map<String, Boolean> choices(UUID userId, String channel) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        jdbc.query("""
                select notification_type, enabled from communications.communication_preferences
                where user_id = ? and channel = ? order by notification_type
                """, rs -> {
            result.put(rs.getString(1), rs.getBoolean(2));
        }, userId, channel);
        return result;
    }

    @Override
    public void set(UUID userId, String channel, String notificationType, boolean enabled) {
        jdbc.update("""
                insert into communications.communication_preferences (preference_id, user_id, channel, notification_type, enabled)
                values (?, ?, ?, ?, ?)
                on conflict (user_id, channel, notification_type) do update set enabled = excluded.enabled
                """, UuidV7.generate(), userId, channel, notificationType, enabled);
    }
}
