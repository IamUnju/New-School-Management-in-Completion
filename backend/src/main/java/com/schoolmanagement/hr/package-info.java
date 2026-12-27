/**
 * Human Resources module. Employees, departments, positions, contracts, qualifications, leave and staff attendance.
 * <p>Owns database schema {@code hr}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Human Resources")
package com.schoolmanagement.hr;

import org.springframework.modulith.ApplicationModule;
