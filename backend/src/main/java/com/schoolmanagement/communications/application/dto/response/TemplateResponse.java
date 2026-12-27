package com.schoolmanagement.communications.application.dto.response;

import java.util.UUID;

/** @param custom the school's own version (otherwise the system default is shown) */
public record TemplateResponse(UUID id, String name, String channel, String languageCode, String subject, String body,
                               boolean custom) {
}
