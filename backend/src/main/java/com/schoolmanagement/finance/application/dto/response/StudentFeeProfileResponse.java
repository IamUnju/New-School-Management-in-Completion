package com.schoolmanagement.finance.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A student's fee account, optional services, discounts and scholarships. */
public record StudentFeeProfileResponse(UUID studentId, String controlNumber, String currencyCode, BigDecimal totalBilled,
                                        BigDecimal totalPaid, BigDecimal balance, BigDecimal credit,
                                        List<OptionalFee> optionalFees, List<Discount> discounts,
                                        List<Award> scholarships) {

    public record OptionalFee(UUID id, UUID categoryId, String categoryName, UUID academicYearId) {
    }

    public record Discount(UUID id, UUID categoryId, String categoryName, UUID academicYearId, String type,
                           BigDecimal value, String reason) {
    }

    public record Award(UUID id, UUID scholarshipId, String scholarshipName, String type, BigDecimal value,
                        LocalDate effectiveFrom, LocalDate effectiveTo) {
    }
}
