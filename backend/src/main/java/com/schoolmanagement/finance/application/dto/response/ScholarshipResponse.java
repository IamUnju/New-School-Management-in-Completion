package com.schoolmanagement.finance.application.dto.response;

import com.schoolmanagement.finance.domain.model.Scholarship;

import java.math.BigDecimal;
import java.util.UUID;

public record ScholarshipResponse(UUID id, String name, String type, BigDecimal value, String sponsorName,
                                  long students) {

    public static ScholarshipResponse from(Scholarship s, long students) {
        return new ScholarshipResponse(s.getId(), s.getName(), s.getType().name(), s.getValue(), s.getSponsorName(), students);
    }
}
