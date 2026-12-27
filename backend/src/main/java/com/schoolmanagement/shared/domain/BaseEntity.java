package com.schoolmanagement.shared.domain;

import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Transient;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.data.domain.Persistable;

import java.util.Objects;
import java.util.UUID;

/**
 * Base class for every JPA entity. The primary key is a UUIDv7 generated in Java before insert.
 * Tables name their key column per table (e.g. {@code school_id}, {@code student_id}), so each
 * entity maps it with {@code @AttributeOverride(name = "id", column = @Column(name = "student_id"))}.
 * Implements {@link Persistable} so Spring Data persists (not merges) new entities even though
 * the id is assigned up front.
 */
@MappedSuperclass
public abstract class BaseEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Transient
    private boolean persisted;

    protected BaseEntity() {
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Assigns the identifier eagerly so it can be referenced (e.g. in events) before flush. */
    public UUID assignId() {
        if (id == null) {
            id = UuidV7.generate();
        }
        return id;
    }

    @Override
    @Transient
    public boolean isNew() {
        return !persisted;
    }

    @PrePersist
    void prePersistBase() {
        assignId();
    }

    @PostPersist
    @PostLoad
    void markPersisted() {
        persisted = true;
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (effectiveClass(this) != effectiveClass(other)) {
            return false;
        }
        BaseEntity that = (BaseEntity) other;
        return id != null && Objects.equals(id, that.getId());
    }

    @Override
    public final int hashCode() {
        return effectiveClass(this).hashCode();
    }

    private static Class<?> effectiveClass(Object object) {
        return object instanceof HibernateProxy proxy
                ? proxy.getHibernateLazyInitializer().getPersistentClass()
                : object.getClass();
    }
}
