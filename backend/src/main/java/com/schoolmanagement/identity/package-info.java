/**
 * Identity module. Users, roles, permissions, sessions, profiles and authentication (password, phone + OTP, JWT).
 * <p>Owns database schema {@code identity}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Identity")
package com.schoolmanagement.identity;

import org.springframework.modulith.ApplicationModule;
