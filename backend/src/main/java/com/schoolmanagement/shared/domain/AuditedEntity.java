package com.schoolmanagement.shared.domain;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an entity whose inserts, updates and deletes are written to the audit trail
 * (audit.activity_logs + audit.record_changes with old/new values as JSONB), in the same transaction.
 * Properties listed in {@link #ignore()} (e.g. password hashes) are never written to the audit trail.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditedEntity {

    /** Property names excluded from old/new values. */
    String[] ignore() default {};
}
