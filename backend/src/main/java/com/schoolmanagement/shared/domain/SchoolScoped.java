package com.schoolmanagement.shared.domain;

import java.util.UUID;

/** An entity that belongs to one school (or to the platform when the id is null). Used by the audit trail. */
public interface SchoolScoped {

    UUID owningSchoolId();
}
