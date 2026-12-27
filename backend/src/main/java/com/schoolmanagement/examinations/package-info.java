/**
 * Examinations module. Grading, assessments, marks, examinations, eligibility, exam numbers, results and report cards.
 * <p>Owns database schema {@code examinations}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Examinations")
package com.schoolmanagement.examinations;

import org.springframework.modulith.ApplicationModule;
