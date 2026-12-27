package com.schoolmanagement.payroll.domain;

import com.schoolmanagement.payroll.domain.model.CalculationType;
import com.schoolmanagement.payroll.domain.model.ComponentType;
import com.schoolmanagement.payroll.domain.model.PayrollPeriod;
import com.schoolmanagement.payroll.domain.model.PayrollRun;
import com.schoolmanagement.payroll.domain.model.RunStatus;
import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import com.schoolmanagement.payroll.domain.model.SalaryComponent.RateSpec;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Effective-dated rates, tax table checks, and the payroll run life cycle. */
class ComponentRatesTest {

    static BigDecimal d(String v) {
        return v == null ? null : new BigDecimal(v);
    }

    @Test
    void theRateValidOnThePayDateApplies() {
        SalaryComponent sdl = new SalaryComponent("SDL", "SDL", ComponentType.EMPLOYER_CONTRIBUTION, CalculationType.PERCENT_OF_GROSS, false, true, 90);
        sdl.replaceRates(List.of(
                new RateSpec(LocalDate.of(2022, 7, 1), LocalDate.of(2023, 6, 30), null, null, null, d("4.0")),
                new RateSpec(LocalDate.of(2023, 7, 1), null, null, null, null, d("3.5"))));
        assertThat(sdl.ratesOn(LocalDate.of(2023, 6, 30)).getFirst().ratePercent()).isEqualByComparingTo("4.0");
        assertThat(sdl.ratesOn(LocalDate.of(2027, 1, 31)).getFirst().ratePercent()).isEqualByComparingTo("3.5");
        assertThat(sdl.ratesOn(LocalDate.of(2020, 1, 31))).isEmpty();
        assertThatThrownBy(() -> sdl.replaceRates(List.of(
                new RateSpec(LocalDate.of(2022, 7, 1), null, null, null, null, d("4")),
                new RateSpec(LocalDate.of(2023, 7, 1), null, null, null, null, d("3.5")))))
                .hasMessageContaining("overlap");
        assertThatThrownBy(() -> sdl.replaceRates(List.of(new RateSpec(LocalDate.of(2023, 7, 1), null, null, null, null, d("150")))))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void taxBracketsMustBeContiguous() {
        SalaryComponent paye = new SalaryComponent("PAYE", "PAYE", ComponentType.DEDUCTION, CalculationType.TAX_TABLE, true, true, 40);
        LocalDate from = LocalDate.of(2023, 7, 1);
        assertThatThrownBy(() -> paye.replaceRates(List.of(
                new RateSpec(from, null, d("0"), d("270000"), d("0"), d("0")),
                new RateSpec(from, null, d("300000"), null, d("0"), d("8")))))
                .hasMessageContaining("start where the previous one ends");
        paye.replaceRates(List.of(
                new RateSpec(from, null, d("0"), d("270000"), d("0"), d("0")),
                new RateSpec(from, null, d("270000"), null, d("0"), d("8"))));
        assertThat(paye.ratesOn(from)).hasSize(2);
        assertThatThrownBy(() -> new SalaryComponent("HOUSE", "Housing", ComponentType.EARNING, CalculationType.TAX_TABLE, true, false, 1))
                .hasMessageContaining("earning");
        assertThatThrownBy(() -> new SalaryComponent("a b", "x", ComponentType.EARNING, CalculationType.FIXED, true, false, 1))
                .hasMessageContaining("code");
    }

    @Test
    void runsAreCalculatedApprovedByAnotherPersonThenPaid() {
        PayrollPeriod period = new PayrollPeriod(YearMonth.of(2027, 2), 20);
        assertThat(period.getName()).isEqualTo("February 2027");
        assertThat(period.getEndDate()).isEqualTo(LocalDate.of(2027, 2, 28));
        PayrollRun run = new PayrollRun(period, 1, OffsetDateTime.now());
        UUID clerk = UUID.randomUUID();
        UUID head = UUID.randomUUID();
        assertThatThrownBy(() -> run.approve(head, OffsetDateTime.now())).hasMessageContaining("calculated");
        run.calculated(clerk, OffsetDateTime.now());
        assertThatThrownBy(() -> run.approve(clerk, OffsetDateTime.now())).hasMessageContaining("cannot approve");
        assertThatThrownBy(() -> run.paid(head, com.schoolmanagement.shared.domain.SchoolTime.today(), "x", OffsetDateTime.now()))
                .hasMessageContaining("approved");
        run.approve(head, OffsetDateTime.now());
        assertThatThrownBy(() -> run.calculated(clerk, OffsetDateTime.now())).hasMessageContaining("recalculated");
        assertThatThrownBy(() -> run.cancel("x")).isInstanceOf(BusinessRuleViolationException.class);
        run.reopen();
        assertThat(run.getStatus()).isEqualTo(RunStatus.CALCULATED);
        run.approve(head, OffsetDateTime.now());
        run.paid(head, LocalDate.of(2027, 2, 28), " EFT-0228 ", OffsetDateTime.now());
        assertThat(run.getStatus()).isEqualTo(RunStatus.PAID);
        assertThat(run.getPaymentReference()).isEqualTo("EFT-0228");
        assertThat(period.open()).isFalse();
        assertThatThrownBy(() -> new PayrollRun(period, 2, OffsetDateTime.now())).hasMessageContaining("closed");
    }
}
