package com.schoolmanagement.audit;

/** Public API of the audit module. */
public interface AuditApi {

    /** Records the activity in the caller's transaction (rolled back with it). */
    void record(AuditActivity activity);

    /**
     * Records the activity in its own transaction, so it survives a rollback of the caller
     * (e.g. failed login attempts).
     */
    void recordIndependently(AuditActivity activity);
}
