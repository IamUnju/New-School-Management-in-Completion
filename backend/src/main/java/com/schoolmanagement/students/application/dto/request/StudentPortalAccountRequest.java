package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Student portal account: username (default: admission number) and an initial password. */
public record StudentPortalAccountRequest(
        @Size(min = 3, max = 50) @Pattern(regexp = "^[a-zA-Z0-9._-]*$") String username,
        @NotBlank @Size(min = 8, max = 128) String password) {
}
