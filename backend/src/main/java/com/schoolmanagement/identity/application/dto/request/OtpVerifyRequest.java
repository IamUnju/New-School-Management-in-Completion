package com.schoolmanagement.identity.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OtpVerifyRequest(@NotBlank @Size(max = 30) String phone,
                               @NotBlank @Pattern(regexp = "\\d{4,8}", message = "must be the numeric code") String code) {
}
