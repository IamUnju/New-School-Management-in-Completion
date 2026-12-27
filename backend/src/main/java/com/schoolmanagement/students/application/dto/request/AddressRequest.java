package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.Size;

public record AddressRequest(
        @Size(max = 500) String address,
        @Size(max = 100) String region,
        @Size(max = 100) String district,
        @Size(max = 100) String ward) {
}
