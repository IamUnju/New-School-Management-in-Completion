/**
 * Cross-cutting technical building blocks shared by every module: base entities, web envelopes,
 * security, tenancy, storage, numbering and configuration. Contains no business rules.
 */
@ApplicationModule(displayName = "Shared Kernel", type = ApplicationModule.Type.OPEN)
package com.schoolmanagement.shared;

import org.springframework.modulith.ApplicationModule;
