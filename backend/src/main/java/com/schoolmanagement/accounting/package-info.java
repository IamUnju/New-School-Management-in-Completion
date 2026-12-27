/**
 * Accounting module. Chart of accounts, financial periods, journals, income, expenses and budgets (double entry).
 * <p>Owns database schema {@code accounting}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Accounting")
package com.schoolmanagement.accounting;

import org.springframework.modulith.ApplicationModule;
