package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.application.dto.request.MobilePaymentRequest;
import com.schoolmanagement.finance.application.dto.request.PortalPaymentRequest;
import com.schoolmanagement.finance.application.dto.response.MobilePaymentResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentMethodResponse;
import com.schoolmanagement.finance.application.dto.response.PortalFeesResponse;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Fees in the parent and student portals. Ownership of the student is checked at the endpoint; here every
 * payment-level request is additionally tied to that student, so another child's receipt is never reachable.
 */
@Service
public class PortalFeesUseCase {

    private final StatementUseCase statements;
    private final PaymentQueriesUseCase payments;
    private final MobilePaymentUseCase mobile;

    public PortalFeesUseCase(StatementUseCase statements, PaymentQueriesUseCase payments, MobilePaymentUseCase mobile) {
        this.statements = statements;
        this.payments = payments;
        this.mobile = mobile;
    }

    /** Not read-only: the statement creates the fee account (control number) the first time it is shown. */
    @Transactional
    public PortalFeesResponse fees(UUID studentId) {
        return new PortalFeesResponse(statements.statement(studentId),
                payments.methods().stream().filter(PaymentMethodResponse::mobileMoney).toList());
    }

    @Transactional(readOnly = true)
    public PaymentQueriesUseCase.ReceiptFile receipt(UUID studentId, UUID paymentId) {
        if (!studentId.equals(payments.get(paymentId).studentId())) {
            throw new ResourceNotFoundException("Payment", paymentId);
        }
        return payments.receipt(paymentId);
    }

    @Transactional
    public MobilePaymentResponse payNow(UUID studentId, PortalPaymentRequest request) {
        return mobile.requestPush(new MobilePaymentRequest(studentId, request.amount(), request.phone(), request.methodCode()));
    }
}
