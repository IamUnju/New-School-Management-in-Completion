package com.schoolmanagement.shared.domain;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The school's business time zone (Africa/Dar_es_Salaam). Domain rules that need "today" without an
 * injected clock (for example date-of-birth and future-date checks inside entities) use this rather than
 * the JVM default zone, which differs between a developer machine, a UTC CI runner and the server.
 */
public final class SchoolTime {

    public static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private SchoolTime() {
    }

    /** Today's date in the school's time zone. */
    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
