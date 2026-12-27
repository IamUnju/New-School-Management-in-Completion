/**
 * Timetable module. Periods, timetable versions, entries, exceptions, room availability and the Timefold solver.
 * <p>Owns database schema {@code timetable}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Timetable")
package com.schoolmanagement.timetable;

import org.springframework.modulith.ApplicationModule;
