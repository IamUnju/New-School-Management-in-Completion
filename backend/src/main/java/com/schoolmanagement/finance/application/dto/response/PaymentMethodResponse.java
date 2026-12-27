package com.schoolmanagement.finance.application.dto.response;

import java.util.UUID;

/** @param mobileMoney can be requested as a USSD push through the gateway */
public record PaymentMethodResponse(UUID id, String code, String name, boolean manualEntry, boolean mobileMoney) {
}
