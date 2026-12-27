/**
 * Finance module. Fee structures, invoices, payments, allocations, receipts, reversals, discounts and scholarships.
 * <p>Owns database schema {@code finance}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Finance")
package com.schoolmanagement.finance;

import org.springframework.modulith.ApplicationModule;
