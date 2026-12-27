/**
 * Events module. School events, audiences, participants, announcements and holidays.
 * <p>Owns database schema {@code events}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Events")
package com.schoolmanagement.events;

import org.springframework.modulith.ApplicationModule;
