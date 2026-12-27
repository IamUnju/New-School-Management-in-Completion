/**
 * Reporting module. Read-only cross-module reports and dashboards via SQL views and read queries. Never writes.
 * <p>Owns no schema; reads other modules only through read-only SQL views.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Reporting")
package com.schoolmanagement.reporting;

import org.springframework.modulith.ApplicationModule;
