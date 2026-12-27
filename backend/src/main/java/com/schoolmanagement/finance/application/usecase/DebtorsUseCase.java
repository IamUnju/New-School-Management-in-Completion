package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.dto.response.DebtorsResponse;
import com.schoolmanagement.finance.application.port.BalanceReader;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Debtors list with ageing. Each unpaid invoice is aged by days past its due date (invoice date when it has none):
 * not yet due, 1–30, 31–60, 61–90 and over 90 days. Students are listed by amount owed, largest first.
 */
@Service
public class DebtorsUseCase {

    private final BalanceReader balances;
    private final StudentsApi students;
    private final CoreApi core;
    private final Clock clock;

    public DebtorsUseCase(BalanceReader balances, StudentsApi students, CoreApi core, Clock clock) {
        this.balances = balances;
        this.students = students;
        this.core = core;
        this.clock = clock;
    }

    public record Filter(UUID classId, UUID gradeLevelId, BigDecimal minBalance, Integer minDaysOverdue) {
    }

    @Transactional(readOnly = true)
    public DebtorsResponse debtors(Filter filter, int page, int size) {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<BalanceReader.InvoiceBalance>> byStudent = balances.outstanding().stream()
                .collect(Collectors.groupingBy(BalanceReader.InvoiceBalance::studentId));

        Map<UUID, StudentsApi.EnrollmentSummary> enrollment = new HashMap<>();
        Map<UUID, CoreApi.ClassSummary> classes = new HashMap<>();
        core.currentAcademicYear().ifPresent(year -> {
            students.activeEnrollments(year.id()).forEach(e -> enrollment.put(e.studentId(), e));
            core.classesOfYear(year.id()).forEach(c -> classes.put(c.id(), c));
        });

        List<DebtorsResponse.Debtor> rows = new ArrayList<>();
        for (Map.Entry<UUID, List<BalanceReader.InvoiceBalance>> entry : byStudent.entrySet()) {
            StudentsApi.EnrollmentSummary e = enrollment.get(entry.getKey());
            CoreApi.ClassSummary schoolClass = e == null ? null : classes.get(e.classId());
            if (filter.classId() != null && (schoolClass == null || !filter.classId().equals(schoolClass.id()))) {
                continue;
            }
            if (filter.gradeLevelId() != null && (schoolClass == null || !filter.gradeLevelId().equals(schoolClass.gradeLevelId()))) {
                continue;
            }
            BigDecimal[] buckets = {Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO};
            LocalDate oldest = null;
            for (BalanceReader.InvoiceBalance invoice : entry.getValue()) {
                LocalDate due = invoice.dueDate() != null ? invoice.dueDate() : invoice.invoiceDate();
                long days = ChronoUnit.DAYS.between(due, today);
                int bucket = days <= 0 ? 0 : days <= 30 ? 1 : days <= 60 ? 2 : days <= 90 ? 3 : 4;
                buckets[bucket] = Money.add(buckets[bucket], invoice.balance());
                oldest = oldest == null || due.isBefore(oldest) ? due : oldest;
            }
            BigDecimal total = Money.sum(List.of(buckets));
            int overdue = oldest == null ? 0 : (int) Math.max(0, ChronoUnit.DAYS.between(oldest, today));
            if (filter.minBalance() != null && total.compareTo(filter.minBalance()) < 0) {
                continue;
            }
            if (filter.minDaysOverdue() != null && overdue < filter.minDaysOverdue()) {
                continue;
            }
            rows.add(new DebtorsResponse.Debtor(entry.getKey(), null, null, schoolClass == null ? null : schoolClass.id(),
                    schoolClass == null ? null : schoolClass.name(), null, null, entry.getValue().size(), oldest, overdue,
                    total, ageing(buckets)));
        }
        rows.sort(Comparator.comparing(DebtorsResponse.Debtor::balance).reversed());

        BigDecimal[] totals = {Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO};
        for (DebtorsResponse.Debtor row : rows) {
            totals[0] = Money.add(totals[0], row.ageing().notDue());
            totals[1] = Money.add(totals[1], row.ageing().days1To30());
            totals[2] = Money.add(totals[2], row.ageing().days31To60());
            totals[3] = Money.add(totals[3], row.ageing().days61To90());
            totals[4] = Money.add(totals[4], row.ageing().over90());
        }
        DebtorsResponse.Summary summary = new DebtorsResponse.Summary(rows.size(), Money.sum(List.of(totals)), ageing(totals));

        int pageSize = Math.min(Math.max(size, 1), PageRequests.MAX_SIZE);
        int from = Math.min(Math.max(page, 0) * pageSize, rows.size());
        List<DebtorsResponse.Debtor> slice = rows.subList(from, Math.min(from + pageSize, rows.size()));
        Map<UUID, StudentsApi.StudentSummary> names = students.findStudents(slice.stream().map(DebtorsResponse.Debtor::studentId).toList())
                .stream().collect(Collectors.toMap(StudentsApi.StudentSummary::id, Function.identity()));
        Map<UUID, StudentsApi.GuardianContact> contacts = students.primaryContacts(
                slice.stream().map(DebtorsResponse.Debtor::studentId).toList());
        List<DebtorsResponse.Debtor> content = slice.stream().map(d -> {
            StudentsApi.StudentSummary s = names.get(d.studentId());
            var contact = java.util.Optional.ofNullable(contacts.get(d.studentId()));
            return new DebtorsResponse.Debtor(d.studentId(), s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(),
                    d.classId(), d.className(), contact.map(StudentsApi.GuardianContact::fullName).orElse(null),
                    contact.map(StudentsApi.GuardianContact::phone).orElse(null), d.openInvoices(), d.oldestDueDate(),
                    d.daysOverdue(), d.balance(), d.ageing());
        }).filter(Objects::nonNull).toList();
        int totalPages = rows.isEmpty() ? 0 : (rows.size() + pageSize - 1) / pageSize;
        int current = Math.max(page, 0);
        return new DebtorsResponse(summary, new PageResponse<>(content, current, pageSize, rows.size(), totalPages,
                current == 0, current >= totalPages - 1));
    }

    private static DebtorsResponse.Ageing ageing(BigDecimal[] b) {
        return new DebtorsResponse.Ageing(b[0], b[1], b[2], b[3], b[4]);
    }
}
