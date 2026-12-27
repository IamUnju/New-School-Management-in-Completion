package com.schoolmanagement.shared.numbering;

import com.schoolmanagement.shared.domain.UuidV7;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/**
 * Per-school, per-type (and optional per-scope) counters for admission, employee, invoice,
 * receipt, examination and journal numbers.
 *
 * <p>The counter row is created or incremented in one {@code INSERT ... ON CONFLICT DO UPDATE}
 * statement, which takes a row lock held until the caller's transaction ends. Concurrent callers
 * therefore queue on the row and always receive distinct values; if the caller rolls back, the
 * increment rolls back too (no gaps from failed operations).
 */
@Service
public class NumberSequenceService {

    private static final String NEXT_VALUE_SQL = """
            INSERT INTO core.number_sequences (sequence_id, school_id, sequence_type, scope_key, current_value, updated_at)
            VALUES (?, ?, ?, ?, 1, now())
            ON CONFLICT (school_id, sequence_type, scope_key)
            DO UPDATE SET current_value = core.number_sequences.current_value + 1, updated_at = now()
            RETURNING current_value
            """;

    private final JdbcTemplate jdbcTemplate;

    public NumberSequenceService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Next value for the school and type, without a scope. */
    @Transactional(propagation = Propagation.REQUIRED)
    public long next(UUID schoolId, SequenceType type) {
        return next(schoolId, type, "");
    }

    /**
     * Next value for the school, type and scope (e.g. the year "2027", or an examination id).
     * Joins the caller's transaction; the row stays locked until it commits.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public long next(UUID schoolId, SequenceType type, String scopeKey) {
        Objects.requireNonNull(schoolId, "schoolId");
        Objects.requireNonNull(type, "type");
        String scope = scopeKey == null ? "" : scopeKey;
        Long value = jdbcTemplate.queryForObject(NEXT_VALUE_SQL, Long.class,
                UuidV7.generate(), schoolId, type.name(), scope);
        if (value == null) {
            throw new IllegalStateException("Sequence returned no value");
        }
        return value;
    }

    /**
     * Next value formatted as {@code prefix + zero-padded number}, e.g.
     * {@code nextFormatted(school, ADMISSION, "2027", "ADM/2027/", 4)} gives {@code ADM/2027/0001}.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public String nextFormatted(UUID schoolId, SequenceType type, String scopeKey, String prefix, int width) {
        long value = next(schoolId, type, scopeKey);
        return (prefix == null ? "" : prefix) + pad(value, width);
    }

    public static String pad(long value, int width) {
        if (width <= 0) {
            return Long.toString(value);
        }
        return String.format("%0" + width + "d", value);
    }
}
