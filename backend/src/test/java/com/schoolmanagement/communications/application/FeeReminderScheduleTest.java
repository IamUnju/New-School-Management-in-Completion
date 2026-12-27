package com.schoolmanagement.communications.application;

import com.schoolmanagement.communications.application.usecase.AutomaticMessages;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Fee reminders: 7 days and 1 day before the due date, then every 7 days while overdue. */
class FeeReminderScheduleTest {

    private final LocalDate due = LocalDate.of(2027, 2, 15);

    @Test
    void remindsSevenDaysAndOneDayBefore() {
        assertThat(AutomaticMessages.feeReminderKind(due, due.minusDays(7))).contains("D7");
        assertThat(AutomaticMessages.feeReminderKind(due, due.minusDays(1))).contains("D1");
        assertThat(AutomaticMessages.feeReminderKind(due, due.minusDays(3))).isEmpty();
        assertThat(AutomaticMessages.feeReminderKind(due, due.minusDays(8))).isEmpty();
        assertThat(AutomaticMessages.feeReminderKind(due, due)).isEmpty();
    }

    @Test
    void remindsWeeklyWhileOverdue() {
        assertThat(AutomaticMessages.feeReminderKind(due, due.plusDays(7))).contains("O7");
        assertThat(AutomaticMessages.feeReminderKind(due, due.plusDays(14))).contains("O14");
        assertThat(AutomaticMessages.feeReminderKind(due, due.plusDays(10))).isEmpty();
        assertThat(AutomaticMessages.feeReminderKind(due, due.plusDays(1))).isEmpty();
    }
}
