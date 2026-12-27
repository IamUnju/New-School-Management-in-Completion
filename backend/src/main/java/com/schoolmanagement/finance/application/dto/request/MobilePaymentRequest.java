package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** Sends a USSD push to the payer's phone for the student's control number. */
public record MobilePaymentRequest(@NotNull UUID studentId,
                                   @NotNull @DecimalMin("100.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                   @NotBlank @Size(max = 30) String phone, @NotBlank @Size(max = 30) String methodCode) {
}
