/**
 * Core module. Schools, settings, academic years and terms, education and grade levels, streams, classes and classrooms.
 * <p>Owns database schema {@code core}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Core")
package com.schoolmanagement.core;

import org.springframework.modulith.ApplicationModule;
