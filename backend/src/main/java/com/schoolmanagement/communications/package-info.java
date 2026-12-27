/**
 * Communications module. Notification templates, outbox, recipients, delivery logs, preferences and SMS/email adapters.
 * <p>Owns database schema {@code communications}.
 * Other modules may use only this module's public {@code *Api} interface (in this package) and
 * the records in its {@code events} package.
 */
@ApplicationModule(displayName = "Communications")
package com.schoolmanagement.communications;

import org.springframework.modulith.ApplicationModule;
