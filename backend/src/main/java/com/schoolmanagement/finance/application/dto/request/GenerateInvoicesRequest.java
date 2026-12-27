package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Invoices for every active enrollment of the term's year, or only one class / one student. */
public record GenerateInvoicesRequest(@NotNull UUID termId, UUID classId, UUID studentId) {
}
