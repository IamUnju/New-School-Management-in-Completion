package com.schoolmanagement.finance.application.dto.response;

import com.schoolmanagement.finance.domain.model.FeeCategory;

import java.util.UUID;

public record FeeCategoryResponse(UUID id, String name, String code, String appliesTo) {

    public static FeeCategoryResponse from(FeeCategory c) {
        return new FeeCategoryResponse(c.getId(), c.getName(), c.getCode(), c.getAppliesTo().name());
    }
}
