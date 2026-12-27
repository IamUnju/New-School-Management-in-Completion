package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Manual entry by the accountant. The reference (bank slip, transaction id) is optional only for cash. */
public record RecordPaymentRequest(@NotNull UUID studentId,
                                   @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                   @NotNull UUID paymentMethodId, @Size(max = 100) String reference,
                                   OffsetDateTime paymentDate, @Size(max = 150) String payerName,
                                   @Size(max = 30) String payerPhone) {
}
