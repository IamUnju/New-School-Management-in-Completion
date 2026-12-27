package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.domain.model.CashAccount;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.payroll.PayrollApi;
import com.schoolmanagement.shared.domain.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Journals caused by other modules' documents (master posting rules):
 * <ul>
 *   <li>confirmed fee payment → Dr cash/bank/mobile money, Cr school fee income;</li>
 *   <li>payment reversal → a reversing journal;</li>
 *   <li>paid payroll → Dr salaries (gross) and employer contributions, Cr bank (net) and each statutory liability.</li>
 * </ul>
 * Each is idempotent (one journal per source document), so redelivered events never post twice.
 */
@Service
public class AutomaticPostingsUseCase {

    private static final Logger log = LoggerFactory.getLogger(AutomaticPostingsUseCase.class);
    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private final PostingService posting;
    private final FinanceApi finance;
    private final PayrollApi payroll;
    private final Clock clock;

    public AutomaticPostingsUseCase(PostingService posting, FinanceApi finance, PayrollApi payroll, Clock clock) {
        this.posting = posting;
        this.finance = finance;
        this.payroll = payroll;
        this.clock = clock;
    }

    @Transactional
    public void feePaymentConfirmed(UUID paymentId) {
        FinanceApi.PaymentSummary payment = finance.findPayment(paymentId).orElse(null);
        if (payment == null) {
            log.warn("Payment {} not found; nothing posted", paymentId);
            return;
        }
        if (!"CONFIRMED".equals(payment.status())) {
            // already reversed before it was posted: the two would cancel out, so neither is posted
            log.info("Payment {} is {}; not posted", paymentId, payment.status());
            return;
        }
        String cash = ChartTemplate.cashAccountCode(CashAccount.ofPaymentMethod(payment.methodCode()));
        String text = "Fee payment " + (payment.receiptNumber() == null ? "" : payment.receiptNumber() + " ") + "(" + payment.methodName() + ")";
        posting.post(new PostingService.Posting(dateOf(payment), text, PostingService.FEE_PAYMENT, paymentId,
                List.of(PostingService.Line.debit(cash, payment.amount(), text),
                        PostingService.Line.credit(ChartTemplate.FEE_INCOME, payment.amount(), text)),
                null, true));
    }

    @Transactional
    public void feePaymentReversed(UUID paymentId, String reason) {
        posting.postedJournalOf(PostingService.FEE_PAYMENT, paymentId).ifPresentOrElse(
                journal -> posting.reverse(journal.getId(), LocalDate.now(clock),
                        "Reversal of " + journal.getReferenceNumber() + " (fee payment reversed: " + reason + ")",
                        PostingService.FEE_REVERSAL, paymentId, null, true),
                () -> log.info("Payment {} has no posted journal; nothing to reverse", paymentId));
    }

    @Transactional
    public void payrollPaid(UUID runId) {
        PayrollApi.RunTotals totals = payroll.paidRunTotals(runId).orElse(null);
        if (totals == null) {
            log.warn("Payroll run {} is not paid; nothing posted", runId);
            return;
        }
        String text = "Payroll " + totals.periodName();
        List<PostingService.Line> lines = new ArrayList<>();
        lines.add(PostingService.Line.debit(ChartTemplate.SALARIES, totals.gross(), "Gross salaries " + totals.periodName()));
        lines.add(PostingService.Line.debit(ChartTemplate.EMPLOYER_CONTRIBUTIONS, totals.employerContributions(), "Employer contributions"));
        lines.add(PostingService.Line.credit(ChartTemplate.BANK, totals.net(), "Net pay " + totals.periodName()));
        BigDecimal debits = totals.gross().add(totals.employerContributions());
        BigDecimal credits = totals.net();
        for (PayrollApi.ComponentTotal c : payroll.componentTotals(runId)) {
            if (("DEDUCTION".equals(c.type()) || "EMPLOYER_CONTRIBUTION".equals(c.type())) && c.amount().signum() > 0) {
                lines.add(PostingService.Line.credit(ChartTemplate.payrollLiability(c.code()), c.amount(), c.name()));
                credits = credits.add(c.amount());
            }
        }
        // deductions not itemised as components (rounding, other): keep the journal balanced
        BigDecimal difference = debits.subtract(credits);
        if (difference.signum() > 0) {
            lines.add(PostingService.Line.credit(ChartTemplate.OTHER_DEDUCTIONS_PAYABLE, difference, "Other deductions"));
        } else if (difference.signum() < 0) {
            lines.add(PostingService.Line.debit(ChartTemplate.SALARIES, difference.negate(), "Adjustment"));
        }
        posting.post(new PostingService.Posting(totals.paymentDate(), text + (totals.reference() == null ? "" : " — " + totals.reference()),
                PostingService.PAYROLL, runId, lines, null, true));
    }

    private LocalDate dateOf(FinanceApi.PaymentSummary payment) {
        return payment.paymentDate() == null ? LocalDate.now(clock) : payment.paymentDate().atZoneSameInstant(ZONE).toLocalDate();
    }

    static BigDecimal zeroIfNull(BigDecimal v) {
        return v == null ? Money.ZERO : v;
    }
}
