package com.schoolmanagement.shared.security.tenant;

/** Thrown when school-owned data is accessed without a selected school. */
public class MissingTenantException extends IllegalStateException {

    public MissingTenantException() {
        super("No school selected for this request. Super Administrators must select a school (X-School-Id header).");
    }
}
