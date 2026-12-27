/**
 * Payroll module. Salary structures, components and rates, payroll periods, runs, records, payslips and payments.
 * <p>Owns database schema {@code payroll}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Payroll")
package com.schoolmanagement.payroll;

import org.springframework.modulith.ApplicationModule;
