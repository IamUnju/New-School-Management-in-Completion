package com.schoolmanagement.identity.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** identifier = username, email or phone number. */
public record PasswordResetRequest(@NotBlank @Size(max = 150) String identifier) {
}
