package com.schoolmanagement.audit.infrastructure.hibernate;

import com.schoolmanagement.shared.domain.BaseEntity;
import org.hibernate.collection.spi.PersistentCollection;

import java.math.BigDecimal;
import java.time.temporal.Temporal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Converts Hibernate state values into JSON-friendly audit values. Collections are skipped. */
final class AuditValueConverter {

    static final Object SKIP = new Object();

    private AuditValueConverter() {
    }

    static Object convert(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof PersistentCollection<?> || value instanceof Collection<?> || value instanceof Map<?, ?>) {
            return SKIP;
        }
        if (value instanceof BaseEntity entity) {
            // associations are recorded by id only; the id getter does not initialise a lazy proxy
            Object id = entity.getId();
            return id == null ? null : id.toString();
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value instanceof BigDecimal decimal ? decimal.toPlainString() : value;
        }
        if (value instanceof UUID || value instanceof Enum<?> || value instanceof Temporal || value instanceof Character) {
            return value.toString();
        }
        return value.toString();
    }
}
