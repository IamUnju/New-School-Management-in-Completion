package com.schoolmanagement.hr.domain;

import com.schoolmanagement.hr.domain.model.ContractType;
import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.EmployeeContract;
import com.schoolmanagement.hr.domain.model.LeaveRequest;
import com.schoolmanagement.hr.domain.model.LeaveStatus;
import com.schoolmanagement.hr.domain.model.LeaveType;
import com.schoolmanagement.hr.domain.model.StaffAttendance;
import com.schoolmanagement.hr.domain.model.StaffAttendanceStatus;
import com.schoolmanagement.hr.domain.service.WorkingDays;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeaveAndWorkingDaysTest {

    static final OffsetDateTime NOW = OffsetDateTime.parse("2027-03-01T08:00:00+03:00");

    @Test
    void workingDaysAreMondayToFriday() {
        // Monday 1 March 2027 to Sunday 14 March 2027: two working weeks
        assertThat(WorkingDays.between(LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 14))).isEqualTo(10);
        assertThat(WorkingDays.between(LocalDate.of(2027, 3, 6), LocalDate.of(2027, 3, 7))).isZero();
        assertThat(WorkingDays.between(LocalDate.of(2027, 3, 7), LocalDate.of(2027, 3, 1))).isZero();
        // leave 25 Feb – 5 Mar counted inside March only: 1–5 March
        assertThat(WorkingDays.overlap(LocalDate.of(2027, 2, 25), LocalDate.of(2027, 3, 5),
                LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31))).isEqualTo(5);
    }

    @Test
    void leaveIsDecidedOnceAndCancelledOnlyBeforeItStarts() {
        LeaveType annual = new LeaveType("Annual leave", 28, true);
        LeaveRequest request = new LeaveRequest(UUID.randomUUID(), annual, LocalDate.of(2027, 3, 8), LocalDate.of(2027, 3, 12), 5,
                "Family", UUID.randomUUID(), NOW);
        assertThat(request.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(request.counts()).isTrue();
        assertThatThrownBy(() -> request.reject(UUID.randomUUID(), " ", NOW)).hasMessageContaining("why");
        request.approve(UUID.randomUUID(), null, NOW);
        assertThatThrownBy(() -> request.approve(UUID.randomUUID(), null, NOW)).hasMessageContaining("already");
        assertThatThrownBy(() -> request.cancel(LocalDate.of(2027, 3, 8))).hasMessageContaining("started");
        request.cancel(LocalDate.of(2027, 3, 5));
        assertThat(request.counts()).isFalse();
        assertThatThrownBy(() -> new LeaveRequest(UUID.randomUUID(), annual, LocalDate.of(2027, 3, 6), LocalDate.of(2027, 3, 7), 0,
                null, null, NOW)).hasMessageContaining("no working day");
        annual.update("Annual leave", 28, true, false);
        assertThatThrownBy(() -> new LeaveRequest(UUID.randomUUID(), annual, LocalDate.of(2027, 3, 8), LocalDate.of(2027, 3, 8), 1,
                null, null, NOW)).hasMessageContaining("no longer");
    }

    @Test
    void contractsAndAttendanceRules() {
        Employee employee = new Employee("S1/EMP/0001", new Employee.Details("Asha", null, "Juma", "FEMALE", null, null, null,
                null, null, LocalDate.of(2026, 1, 5)));
        assertThatThrownBy(() -> new EmployeeContract(employee, ContractType.CONTRACT, LocalDate.of(2027, 1, 1), null,
                BigDecimal.TEN, null, NOW)).hasMessageContaining("end date");
        EmployeeContract contract = new EmployeeContract(employee, ContractType.CONTRACT, LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 4, 15), new BigDecimal("900000"), null, NOW);
        assertThat(contract.expiresWithin(LocalDate.of(2027, 3, 1), 60)).isTrue();
        assertThat(contract.expiresWithin(LocalDate.of(2027, 1, 1), 60)).isFalse();
        contract.end(LocalDate.of(2027, 3, 31), true);
        assertThatThrownBy(() -> contract.end(null, false)).isInstanceOf(BusinessRuleViolationException.class);
        StaffAttendance day = new StaffAttendance(UUID.randomUUID(), LocalDate.of(2027, 3, 1));
        assertThatThrownBy(() -> day.mark(StaffAttendanceStatus.ABSENT, LocalTime.of(8, 0), null, null, null))
                .hasMessageContaining("no check-in");
        assertThatThrownBy(() -> day.mark(StaffAttendanceStatus.PRESENT, LocalTime.of(8, 0), LocalTime.of(7, 0), null, null))
                .hasMessageContaining("after check-in");
        day.mark(StaffAttendanceStatus.LATE, LocalTime.of(8, 40), LocalTime.of(16, 0), " traffic ", null);
        assertThat(day.getRemarks()).isEqualTo("traffic");
        assertThatThrownBy(() -> employee.setPaymentDetails(null, "0150123456700", null, null)).hasMessageContaining("bank");
    }
}
