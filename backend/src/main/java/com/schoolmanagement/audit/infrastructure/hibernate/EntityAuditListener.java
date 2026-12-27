package com.schoolmanagement.audit.infrastructure.hibernate;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.application.port.AuditContext;
import com.schoolmanagement.audit.application.port.AuditEntry;
import com.schoolmanagement.audit.application.port.AuditWriter;
import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.event.spi.PostDeleteEvent;
import org.hibernate.event.spi.PostDeleteEventListener;
import org.hibernate.event.spi.PostInsertEvent;
import org.hibernate.event.spi.PostInsertEventListener;
import org.hibernate.event.spi.PostUpdateEvent;
import org.hibernate.event.spi.PostUpdateEventListener;
import org.hibernate.persister.entity.EntityPersister;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Records inserts, updates and deletes of {@code @AuditedEntity} entities.
 *
 * <p>Values are captured when Hibernate executes the statement, but rows are written in a
 * before-transaction-completion callback: by then every (batched) statement of the flush has
 * reached the database, so the audit rows' foreign keys (school, user) are satisfied, and they
 * commit or roll back together with the change itself.
 */
public class EntityAuditListener implements PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener {

    private final AuditWriter writer;
    private final Map<Class<?>, Set<String>> ignoredByType = new ConcurrentHashMap<>();

    public EntityAuditListener(AuditWriter writer) {
        this.writer = writer;
    }

    @Override
    public void onPostInsert(PostInsertEvent event) {
        Set<String> ignored = ignoredProperties(event.getEntity());
        if (ignored == null) {
            return;
        }
        Map<String, Object> newValues = values(event.getPersister(), event.getState(), null, ignored);
        enqueue(event.getSession(), event.getEntity(), event.getId(), AuditAction.CREATE, null, newValues);
    }

    @Override
    public void onPostUpdate(PostUpdateEvent event) {
        Set<String> ignored = ignoredProperties(event.getEntity());
        if (ignored == null) {
            return;
        }
        int[] dirty = event.getDirtyProperties();
        Object[] oldState = event.getOldState();
        Map<String, Object> newValues = values(event.getPersister(), event.getState(), dirty, ignored);
        Map<String, Object> oldValues = oldState == null ? null
                : values(event.getPersister(), oldState, dirty, ignored);
        if (newValues.isEmpty() && (oldValues == null || oldValues.isEmpty())) {
            return; // only ignored or collection properties changed
        }
        enqueue(event.getSession(), event.getEntity(), event.getId(), AuditAction.UPDATE, oldValues, newValues);
    }

    @Override
    public void onPostDelete(PostDeleteEvent event) {
        Set<String> ignored = ignoredProperties(event.getEntity());
        if (ignored == null) {
            return;
        }
        Map<String, Object> oldValues = values(event.getPersister(), event.getDeletedState(), null, ignored);
        enqueue(event.getSession(), event.getEntity(), event.getId(), AuditAction.DELETE, oldValues, null);
    }

    @Override
    public boolean requiresPostCommitHandling(EntityPersister persister) {
        return false;
    }

    private void enqueue(SharedSessionContractImplementor session, Object entity, Object id, AuditAction action,
                         Map<String, Object> oldValues, Map<String, Object> newValues) {
        UUID schoolId = entity instanceof SchoolScoped scoped ? scoped.owningSchoolId() : AuditContext.currentSchoolId();
        AuditEntry entry = new AuditEntry(schoolId, AuditContext.currentUserId(), action.name(), moduleOf(entity),
                entity.getClass().getSimpleName(), id instanceof UUID uuid ? uuid : null, AuditContext.clientIp(),
                oldValues, newValues);
        session.getTransactionCompletionCallbacks().registerCallback(
                (SharedSessionContractImplementor completing) -> completing.doWork(connection -> writer.write(connection, entry)));
    }

    /** Null when the entity is not audited; otherwise the property names to leave out. */
    private Set<String> ignoredProperties(Object entity) {
        Class<?> type = org.hibernate.Hibernate.getClassLazy(entity);
        AuditedEntity audited = type.getAnnotation(AuditedEntity.class);
        if (audited == null) {
            return null;
        }
        return ignoredByType.computeIfAbsent(type, t -> new HashSet<>(Arrays.asList(audited.ignore())));
    }

    private static Map<String, Object> values(EntityPersister persister, Object[] state, int[] onlyIndexes,
                                              Set<String> ignored) {
        String[] names = persister.getPropertyNames();
        Map<String, Object> values = new LinkedHashMap<>();
        if (onlyIndexes != null) {
            for (int index : onlyIndexes) {
                put(values, names[index], state[index], ignored);
            }
        } else {
            for (int i = 0; i < names.length; i++) {
                put(values, names[i], state[i], ignored);
            }
        }
        return values;
    }

    private static void put(Map<String, Object> values, String name, Object raw, Set<String> ignored) {
        if (ignored.contains(name)) {
            return;
        }
        Object converted = AuditValueConverter.convert(raw);
        if (converted != AuditValueConverter.SKIP) {
            values.put(name, converted);
        }
    }

    /** com.schoolmanagement.&lt;module&gt;.... → module. */
    private static String moduleOf(Object entity) {
        String[] parts = org.hibernate.Hibernate.getClassLazy(entity).getPackageName().split("\\.");
        return parts.length > 2 ? parts[2] : "unknown";
    }
}
