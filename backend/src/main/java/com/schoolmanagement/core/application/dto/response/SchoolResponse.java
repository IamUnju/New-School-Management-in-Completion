package com.schoolmanagement.core.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SchoolResponse(UUID id, String code, String name, String registrationNumber, String schoolType,
                             String email, String phone, String address, String logoUrl, String countryCode,
                             String currencyCode, boolean active, OffsetDateTime createdAt) {
}
