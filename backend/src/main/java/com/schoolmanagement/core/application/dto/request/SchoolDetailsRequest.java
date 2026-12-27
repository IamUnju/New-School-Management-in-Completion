package com.schoolmanagement.core.application.dto.request;

import com.schoolmanagement.core.domain.model.School;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SchoolDetailsRequest(@NotBlank @Size(max = 200) String name,
                                   @Size(max = 100) String registrationNumber,
                                   School.SchoolType schoolType,
                                   @Email @Size(max = 150) String email,
                                   @Size(max = 30) String phone,
                                   @Size(max = 500) String address) {
}
