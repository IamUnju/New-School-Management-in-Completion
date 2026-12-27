package com.schoolmanagement.payroll.domain;

import com.schoolmanagement.payroll.domain.model.ComponentType;
import com.schoolmanagement.payroll.domain.service.DefaultPayroll;
import com.schoolmanagement.payroll.domain.service.PayrollCalculator;
import com.schoolmanagement.payroll.domain.service.PayrollCalculator.Line;
import com.schoolmanagement.payroll.domain.service.PayrollCalculator.Rate;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gross, each deduction type, PAYE brackets, employer contributions and net pay, with the default Tanzanian rates. */
class PayrollCalculatorTest {

    static final PayrollCalculator.Basic BASIC = new PayrollCalculator.Basic(UUID.randomUUID(), "BASIC", "Basic salary");

    /** A default component as a calculator line, with an optional amount. */
    static Line line(String code, String amount) {
        DefaultPayroll.ComponentDefinition d = DefaultPayroll.COMPONENTS.stream().filter(c -> c.code().equals(code)).findFirst().orElseThrow();
        List<Rate> rates = d.rates().stream().map(r -> new Rate(r.lower(), r.upper(), r.fixedAmount(), r.ratePercent())).toList();
        return new Line(UUID.randomUUID(), d.code(), d.name(), d.type(), d.calculation(), d.taxable(), d.sortOrder(),
                amount == null ? null : new BigDecimal(amount), rates);
    }

    static List<Line> standard() {
        return new ArrayList<>(List.of(line("NSSF", null), line("PAYE", null), line("NSSF_ER", null), line("WCF", null), line("SDL", null)));
    }

    static PayrollCalculator.Result pay(String basic, int workingDays, int unpaid, List<Line> lines) {
        return PayrollCalculator.calculate(new PayrollCalculator.Input(BASIC, new BigDecimal(basic), workingDays,
                BigDecimal.valueOf(unpaid), lines));
    }

    static BigDecimal amount(PayrollCalculator.Result r, String code) {
        return r.item(code).orElseThrow(() -> new AssertionError("no " + code)).amount();
    }

    @ParameterizedTest(name = "PAYE on {0} = {1}")
    @CsvSource({
            "0, 0", "250000, 0", "270000, 0",
            "400000, 10400",       // 8% of 130,000
            "520000, 20000",
            "600000, 36000",       // 20,000 + 20% of 80,000
            "760000, 68000",
            "900000, 103000",      // 68,000 + 25% of 140,000
            "1000000, 128000",
            "1500000, 278000",     // 128,000 + 30% of 500,000
    })
    void payeFollowsEveryBracketOfTheTable(String income, String tax) {
        assertThat(PayrollCalculator.tax(line("PAYE", null).rates(), new BigDecimal(income))).isEqualByComparingTo(tax);
    }

    @Test
    void grossDeductionsEmployerContributionsAndNet() {
        List<Line> lines = standard();
        lines.add(line("HOUSING", "100000"));
        lines.add(line("HESLB", null));
        lines.add(line("LOAN", "50000"));
        var r = pay("1200000", 22, 0, lines);
        assertThat(r.gross()).isEqualByComparingTo("1300000");                 // basic + housing
        assertThat(amount(r, "NSSF")).isEqualByComparingTo("130000");          // 10% of gross, before tax
        assertThat(r.taxableIncome()).isEqualByComparingTo("1170000");
        assertThat(amount(r, "PAYE")).isEqualByComparingTo("179000");          // 128,000 + 30% of 170,000
        assertThat(amount(r, "HESLB")).isEqualByComparingTo("180000");         // 15% of basic
        assertThat(amount(r, "LOAN")).isEqualByComparingTo("50000");
        assertThat(r.totalDeductions()).isEqualByComparingTo("539000");
        assertThat(r.net()).isEqualByComparingTo("761000");
        assertThat(amount(r, "NSSF_ER")).isEqualByComparingTo("130000");
        assertThat(amount(r, "WCF")).isEqualByComparingTo("6500");             // 0.5% of gross
        assertThat(amount(r, "SDL")).isEqualByComparingTo("45500");            // 3.5% of gross
        assertThat(r.employerContributions()).isEqualByComparingTo("182000");
        assertThat(r.net()).isEqualByComparingTo(r.gross().subtract(r.totalDeductions()));
        assertThat(r.items().getFirst().code()).isEqualTo("BASIC");
        assertThat(r.warnings()).isEmpty();
    }

    @Test
    void unpaidLeaveReducesBasicPayAndEverythingCalculatedFromIt() {
        var r = pay("1100000", 22, 2, standard());
        assertThat(r.earnedBasic()).isEqualByComparingTo("1000000");           // 1,100,000 × 20 / 22
        assertThat(r.unpaidLeaveDeduction()).isEqualByComparingTo("100000");
        assertThat(r.gross()).isEqualByComparingTo("1000000");
        assertThat(amount(r, "NSSF")).isEqualByComparingTo("100000");
        assertThat(amount(r, "PAYE")).isEqualByComparingTo("103000");          // on 900,000
        assertThat(r.net()).isEqualByComparingTo("797000");
        // more unpaid days than working days: no basic pay at all, never negative days
        var all = pay("1100000", 22, 30, standard());
        assertThat(all.earnedBasic()).isEqualByComparingTo("0");
        assertThat(all.net()).isEqualByComparingTo("0");
    }

    @Test
    void lowPayIsTaxFreeButStillPaysNssf() {
        var r = pay("300000", 22, 0, standard());
        assertThat(amount(r, "NSSF")).isEqualByComparingTo("30000");
        assertThat(r.taxableIncome()).isEqualByComparingTo("270000");
        assertThat(amount(r, "PAYE")).isEqualByComparingTo("0");
        assertThat(r.net()).isEqualByComparingTo("270000");
    }

    @Test
    void nonTaxableEarningsAddToGrossButNotToTax() {
        List<Line> lines = standard();
        lines.add(new Line(UUID.randomUUID(), "MEAL", "Meal allowance", ComponentType.EARNING,
                com.schoolmanagement.payroll.domain.model.CalculationType.FIXED, false, 25, new BigDecimal("50000"), List.of()));
        lines.add(new Line(UUID.randomUUID(), "RESP", "Responsibility (10% of basic)", ComponentType.EARNING,
                com.schoolmanagement.payroll.domain.model.CalculationType.PERCENT_OF_BASIC, true, 26, null,
                List.of(new Rate(null, null, BigDecimal.ZERO, new BigDecimal("10")))));
        var r = pay("800000", 22, 0, lines);
        assertThat(amount(r, "RESP")).isEqualByComparingTo("80000");
        assertThat(r.gross()).isEqualByComparingTo("930000");
        assertThat(amount(r, "NSSF")).isEqualByComparingTo("93000");
        assertThat(r.taxableIncome()).isEqualByComparingTo("787000");          // 880,000 taxable − 93,000
        assertThat(amount(r, "PAYE")).isEqualByComparingTo("74750");           // 68,000 + 25% of 27,000
    }

    @Test
    void anEmployeeAmountReplacesThePercentage() {
        List<Line> lines = standard();
        lines.add(line("HESLB", "75000"));
        assertThat(amount(pay("1000000", 22, 0, lines), "HESLB")).isEqualByComparingTo("75000");
    }

    @Test
    void invalidInputIsRefused() {
        assertThatThrownBy(() -> pay("-1", 22, 0, standard())).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> pay("100", 0, 0, standard())).hasMessageContaining("working day");
        List<Line> lines = standard();
        lines.add(new Line(UUID.randomUUID(), "BAD", "Bad", ComponentType.EARNING,
                com.schoolmanagement.payroll.domain.model.CalculationType.PERCENT_OF_GROSS, true, 1, null, List.of()));
        assertThatThrownBy(() -> pay("100", 22, 0, lines)).hasMessageContaining("earning");
        List<Line> heavy = standard();
        heavy.add(line("LOAN", "900000"));
        assertThat(pay("500000", 22, 0, heavy).warnings()).anyMatch(w -> w.contains("larger than gross"));
    }
}
