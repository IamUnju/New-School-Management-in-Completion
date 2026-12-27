package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** "Pay now" from the parent portal: a USSD push to the parent's phone for the child's control number. */
public record PortalPaymentRequest(@NotNull @DecimalMin("100.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                   @NotBlank @Size(max = 30) String phone,
                                   @NotBlank @Size(max = 30) String methodCode) {
}
