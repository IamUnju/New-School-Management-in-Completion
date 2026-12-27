package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.Size;

public record DecisionRequest(@Size(max = 1000) String note) {
}
