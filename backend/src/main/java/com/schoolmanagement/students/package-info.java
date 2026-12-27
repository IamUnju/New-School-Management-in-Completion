/**
 * Students module. Students, guardians, enrollments, transfers, documents, medical records, attendance and discipline.
 * <p>Owns database schema {@code students}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Students")
package com.schoolmanagement.students;

import org.springframework.modulith.ApplicationModule;
