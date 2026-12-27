package com.schoolmanagement.payroll.domain.service;

import com.schoolmanagement.payroll.domain.model.CalculationType;
import com.schoolmanagement.payroll.domain.model.ComponentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Starting payroll set-up for a school (Tanzania mainland, rates effective 1 July 2023): PAYE resident monthly table,
 * NSSF 10% + 10%, WCF 0.5%, SDL 3.5%, HESLB 15% of basic. Schools change rates by adding new effective-dated rates;
 * nothing here is used at calculation time.
 */
public final class DefaultPayroll {

    private DefaultPayroll() {
    }

    public static final LocalDate EFFECTIVE_FROM = LocalDate.of(2023, 7, 1);

    public record RateDefinition(BigDecimal lower, BigDecimal upper, BigDecimal fixedAmount, BigDecimal ratePercent) {
    }

    /**
     * @param inStandardStructure part of the "Standard" salary structure created with the defaults
     */
    public record ComponentDefinition(String code, String name, ComponentType type, CalculationType calculation,
                                      boolean taxable, boolean statutory, int sortOrder, boolean inStandardStructure,
                                      List<RateDefinition> rates) {
    }

    public static final String BASIC = "BASIC";

    public static final List<ComponentDefinition> COMPONENTS = List.of(
            new ComponentDefinition(BASIC, "Basic salary", ComponentType.EARNING, CalculationType.FIXED, true, false, 0, true, List.of()),
            new ComponentDefinition("HOUSING", "Housing allowance", ComponentType.EARNING, CalculationType.FIXED, true, false, 10, true,
                    List.of(rate(null, null, "0", "0"))),
            new ComponentDefinition("TRANSPORT", "Transport allowance", ComponentType.EARNING, CalculationType.FIXED, true, false, 20, true,
                    List.of(rate(null, null, "0", "0"))),
            new ComponentDefinition("NSSF", "NSSF (employee 10%)", ComponentType.DEDUCTION, CalculationType.PERCENT_OF_GROSS, false, true, 30, true,
                    List.of(rate(null, null, "0", "10"))),
            new ComponentDefinition("PAYE", "PAYE", ComponentType.DEDUCTION, CalculationType.TAX_TABLE, true, true, 40, true, List.of(
                    rate("0", "270000", "0", "0"),
                    rate("270000", "520000", "0", "8"),
                    rate("520000", "760000", "20000", "20"),
                    rate("760000", "1000000", "68000", "25"),
                    rate("1000000", null, "128000", "30"))),
            new ComponentDefinition("HESLB", "HESLB loan repayment (15% of basic)", ComponentType.DEDUCTION, CalculationType.PERCENT_OF_BASIC,
                    true, true, 50, false, List.of(rate(null, null, "0", "15"))),
            new ComponentDefinition("LOAN", "Salary advance / loan", ComponentType.DEDUCTION, CalculationType.FIXED, true, false, 60, false,
                    List.of(rate(null, null, "0", "0"))),
            new ComponentDefinition("NSSF_ER", "NSSF (employer 10%)", ComponentType.EMPLOYER_CONTRIBUTION, CalculationType.PERCENT_OF_GROSS,
                    false, true, 70, true, List.of(rate(null, null, "0", "10"))),
            new ComponentDefinition("WCF", "WCF (0.5%)", ComponentType.EMPLOYER_CONTRIBUTION, CalculationType.PERCENT_OF_GROSS, false, true, 80, true,
                    List.of(rate(null, null, "0", "0.5"))),
            new ComponentDefinition("SDL", "SDL (3.5%)", ComponentType.EMPLOYER_CONTRIBUTION, CalculationType.PERCENT_OF_GROSS, false, true, 90, true,
                    List.of(rate(null, null, "0", "3.5"))));

    private static RateDefinition rate(String lower, String upper, String fixed, String percent) {
        return new RateDefinition(lower == null ? null : new BigDecimal(lower), upper == null ? null : new BigDecimal(upper),
                new BigDecimal(fixed), new BigDecimal(percent));
    }
}
