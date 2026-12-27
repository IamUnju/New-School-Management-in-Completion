package com.schoolmanagement.audit.infrastructure.hibernate;

import com.schoolmanagement.audit.application.port.AuditWriter;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;
import org.springframework.stereotype.Component;

/** Registers the entity audit listener with Hibernate on startup. */
@Component
class AuditListenerRegistrar {

    private final EntityManagerFactory entityManagerFactory;
    private final AuditWriter auditWriter;

    AuditListenerRegistrar(EntityManagerFactory entityManagerFactory, AuditWriter auditWriter) {
        this.entityManagerFactory = entityManagerFactory;
        this.auditWriter = auditWriter;
    }

    @PostConstruct
    void register() {
        EventListenerRegistry registry = entityManagerFactory.unwrap(SessionFactoryImplementor.class)
                .getServiceRegistry().requireService(EventListenerRegistry.class);
        EntityAuditListener listener = new EntityAuditListener(auditWriter);
        registry.appendListeners(EventType.POST_INSERT, listener);
        registry.appendListeners(EventType.POST_UPDATE, listener);
        registry.appendListeners(EventType.POST_DELETE, listener);
    }
}
