/**
 * Audit module. Activity logs, record changes and approval workflows.
 * <p>Owns database schema {@code audit}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Audit")
package com.schoolmanagement.audit;

import org.springframework.modulith.ApplicationModule;
