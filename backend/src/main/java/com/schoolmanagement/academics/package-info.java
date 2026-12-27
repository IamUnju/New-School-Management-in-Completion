/**
 * Academics module. Subjects, curriculum, class subjects, combinations, electives, teacher assignments and the academic calendar.
 * <p>Owns database schema {@code academics}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Academics")
package com.schoolmanagement.academics;

import org.springframework.modulith.ApplicationModule;
