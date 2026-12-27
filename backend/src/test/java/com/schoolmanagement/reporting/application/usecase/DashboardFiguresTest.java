package com.schoolmanagement.reporting.application.usecase;

import com.schoolmanagement.reporting.application.dto.response.DashboardResponses;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The arithmetic behind the dashboards: term totals, collection rate, and a continuous day axis. */
class DashboardFiguresTest {

    private static DashboardResponses.GradeCollection grade(String name, String billed, String paid) {
        BigDecimal b = new BigDecimal(billed);
        BigDecimal p = new BigDecimal(paid);
        return new DashboardResponses.GradeCollection(name, 1, b, p, b.subtract(p), null);
    }

    @Test
    void termTotalsAddUpEveryGradeLevel() {
        DashboardResponses.FeeSummary summary = DashboardUseCase.summarise(List.of(
                grade("Form 1", "600000.00", "150000.00"), grade("Form 2", "400000.00", "400000.00")));
        assertThat(summary.billed()).isEqualByComparingTo("1000000");
        assertThat(summary.paid()).isEqualByComparingTo("550000");
        assertThat(summary.balance()).isEqualByComparingTo("450000");
        assertThat(summary.percentPaid()).isEqualByComparingTo("55.00");
    }

    @Test
    void collectionRateRoundsToTwoDecimals() {
        assertThat(DashboardUseCase.summarise(List.of(grade("Form 1", "300000.00", "100000.00"))).percentPaid())
                .isEqualByComparingTo("33.33");
    }

    @Test
    void nothingBilledCountsAsFullyPaid() {
        DashboardResponses.FeeSummary summary = DashboardUseCase.summarise(List.of());
        assertThat(summary.billed()).isEqualByComparingTo("0");
        assertThat(summary.percentPaid()).isEqualByComparingTo("100");
    }

    @Test
    void missingDaysAreFilledWithZero() {
        LocalDate from = LocalDate.of(2027, 3, 1);
        List<DashboardResponses.DayAmount> days = DashboardUseCase.fillDays(List.of(
                new DashboardResponses.DayAmount(from.plusDays(2), new BigDecimal("5000.00"))), from, from.plusDays(4));
        assertThat(days).hasSize(5);
        assertThat(days).extracting(DashboardResponses.DayAmount::date).first().isEqualTo(from);
        assertThat(days.get(2).amount()).isEqualByComparingTo("5000");
        assertThat(days.get(0).amount()).isEqualByComparingTo("0");
        assertThat(DashboardUseCase.total(days)).isEqualByComparingTo("5000");
    }
}
