package com.schoolmanagement.examinations.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ExaminationResponse(UUID id, UUID academicYearId, UUID termId, String termName, String name, String type,
                                  LocalDate startDate, LocalDate endDate, String status, String nextStatus,
                                  boolean issuesNumbers, long numbersIssued, List<Rule> clearanceRules) {

    public record Rule(UUID id, UUID gradeLevelId, String gradeLevelName, BigDecimal minimumPercentPaid,
                       boolean includeArrears) {
    }
}
