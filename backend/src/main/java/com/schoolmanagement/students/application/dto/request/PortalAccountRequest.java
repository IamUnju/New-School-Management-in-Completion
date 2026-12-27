package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Optional username for a parent portal account (default: "p" + phone digits). */
public record PortalAccountRequest(@Size(min = 3, max = 50) @Pattern(regexp = "^[a-zA-Z0-9._-]*$") String username) {
}
