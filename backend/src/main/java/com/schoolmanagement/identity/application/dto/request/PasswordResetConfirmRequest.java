package com.schoolmanagement.identity.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmRequest(@NotBlank @Size(max = 150) String identifier,
                                          @NotBlank @Pattern(regexp = "\\d{4,8}", message = "must be the numeric code") String code,
                                          @NotBlank @Size(min = 8, max = 128) String newPassword) {
}
