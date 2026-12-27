package com.schoolmanagement.communications.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The school's own version of a template. */
public record TemplateRequest(@NotBlank @Size(max = 100) String name, @Pattern(regexp = "SMS|EMAIL") String channel,
                              @Pattern(regexp = "sw|en") String languageCode, @Size(max = 200) String subject,
                              @NotBlank @Size(max = 1000) String body) {
}
