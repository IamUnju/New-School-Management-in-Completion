package com.schoolmanagement.accounting;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Public API of the accounting module. Works on the current school. */
public interface AccountingApi {

    /** Reference number of the live journal posted for a source document (e.g. FEE_PAYMENT + payment id). */
    Optional<String> journalReferenceOf(String sourceModule, UUID sourceId);

    /** Money held now in cash, bank and mobile-money accounts (dashboards). */
    CashPosition cashPosition();

    record CashPosition(BigDecimal cash, BigDecimal bank, BigDecimal mobile) {

        public BigDecimal total() {
            return cash.add(bank).add(mobile);
        }
    }
}
