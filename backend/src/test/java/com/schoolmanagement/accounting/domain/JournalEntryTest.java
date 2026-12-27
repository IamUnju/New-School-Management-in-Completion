package com.schoolmanagement.accounting.domain;

import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.model.JournalStatus;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JournalEntryTest {

    private final UUID cash = UUID.randomUUID();
    private final UUID income = UUID.randomUUID();

    private JournalEntry draft() {
        return new JournalEntry(UUID.randomUUID(), "JV-2027-00001", LocalDate.of(2027, 2, 1), "Test", "MANUAL", null, null,
                UUID.randomUUID(), OffsetDateTime.now());
    }

    @Test
    void balancedJournalPostsAndFreezes() {
        JournalEntry j = draft();
        j.debit(cash, new BigDecimal("1500.505"), "cash");
        j.credit(income, new BigDecimal("1500.51"), "fees");
        j.post(OffsetDateTime.now());
        assertThat(j.getStatus()).isEqualTo(JournalStatus.POSTED);
        assertThat(j.totalDebit()).isEqualByComparingTo("1500.51");
        assertThatThrownBy(() -> j.debit(cash, BigDecimal.ONE, "late")).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> j.post(OffsetDateTime.now())).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void unbalancedOrOneSidedJournalsAreRefused() {
        JournalEntry unbalanced = draft();
        unbalanced.debit(cash, new BigDecimal("100"), null);
        unbalanced.credit(income, new BigDecimal("90"), null);
        assertThatThrownBy(() -> unbalanced.post(OffsetDateTime.now())).hasMessageContaining("does not balance");

        JournalEntry single = draft();
        single.debit(cash, new BigDecimal("100"), null);
        assertThatThrownBy(() -> single.post(OffsetDateTime.now())).hasMessageContaining("at least one debit and one credit");

        JournalEntry zero = draft();
        zero.debit(cash, BigDecimal.ZERO, null);
        zero.credit(income, BigDecimal.ZERO, null);
        assertThat(zero.getLines()).isEmpty();
        assertThatThrownBy(() -> zero.debit(cash, new BigDecimal("-1"), null)).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void onlyPostedJournalsCanBeMarkedReversed() {
        JournalEntry j = draft();
        assertThatThrownBy(j::markReversed).isInstanceOf(BusinessRuleViolationException.class);
        j.debit(cash, BigDecimal.TEN, null);
        j.credit(income, BigDecimal.TEN, null);
        j.post(OffsetDateTime.now());
        j.markReversed();
        assertThat(j.getStatus()).isEqualTo(JournalStatus.REVERSED);
        assertThatThrownBy(j::markReversed).isInstanceOf(BusinessRuleViolationException.class);
    }
}
