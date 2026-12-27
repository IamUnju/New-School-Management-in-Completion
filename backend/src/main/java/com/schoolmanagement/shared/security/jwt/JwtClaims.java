package com.schoolmanagement.shared.security.jwt;

/** Custom claim names used in access tokens. */
public final class JwtClaims {

    public static final String USER_ID = "uid";
    public static final String SCHOOL_ID = "school_id";
    public static final String ROLES = "roles";
    public static final String PERMISSIONS = "permissions";
    public static final String SUPER_ADMINISTRATOR = "super_admin";
    public static final String SESSION_ID = "sid";

    private JwtClaims() {
    }
}
