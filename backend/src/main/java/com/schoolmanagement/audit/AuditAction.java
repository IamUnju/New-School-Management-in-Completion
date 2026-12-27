package com.schoolmanagement.audit;

/** Actions recorded in audit.activity_logs.action. */
public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    LOGIN,
    LOGIN_FAILED,
    LOGOUT,
    PASSWORD_RESET,
    PASSWORD_CHANGE,
    APPROVE,
    REJECT,
    REVERSE,
    PUBLISH,
    OVERRIDE,
    EXPORT
}
