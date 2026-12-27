package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.finance.application.dto.response.ReversalRequestResponse;
import com.schoolmanagement.finance.domain.model.FeeInvoice;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentReversalRequest;
import com.schoolmanagement.finance.domain.model.ReversalRequestStatus;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.repository.PaymentReversalRequestRepository;
import com.schoolmanagement.finance.events.PaymentReversedEvent;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Payment reversal in two steps: someone requests it with a reason, a different person holding
 * FINANCE_PAYMENT_REVERSE approves (the payment is reversed, allocations removed, invoice statuses refreshed,
 * PaymentReversedEvent published, audited) or rejects it.
 */
@Service
public class PaymentReversalUseCase {

    private final PaymentReversalRequestRepository requests;
    private final PaymentRepository payments;
    private final FeeAccounts accounts;
    private final PaymentPostingService posting;
    private final StudentsApi students;
    private final IdentityApi identity;
    private final AuditApi audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ApprovalApi approvals;

    public static final String ENTITY = "PaymentReversalRequest";

    public PaymentReversalUseCase(PaymentReversalRequestRepository requests, PaymentRepository payments,
                                  FeeAccounts accounts, PaymentPostingService posting, StudentsApi students,
                                  IdentityApi identity, AuditApi audit, ApplicationEventPublisher events, Clock clock,
                                  ApprovalApi approvals) {
        this.approvals = approvals;
        this.requests = requests;
        this.payments = payments;
        this.accounts = accounts;
        this.posting = posting;
        this.students = students;
        this.identity = identity;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public ReversalRequestResponse request(UUID paymentId, String reason) {
        Payment payment = payments.findDetailed(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        if (requests.existsByPaymentIdAndStatus(paymentId, ReversalRequestStatus.PENDING)) {
            throw new BusinessRuleViolationException("REVERSAL_PENDING", "A reversal of this payment is already waiting for approval.");
        }
        PaymentReversalRequest request = requests.save(new PaymentReversalRequest(payment, reason, CurrentUser.userId(),
                OffsetDateTime.now(clock)));
        requests.flush();
        String receipt = payment.receipt().map(r -> r.getReceiptNumber()).orElse(payment.getReference());
        approvals.submit(ApprovalApi.PAYMENT_REVERSAL, ENTITY, request.getId(), "Reverse payment " + receipt + ": " + reason.trim(),
                payment.getAmount(), CurrentUser.userId());
        return toResponse(request, new HashMap<>(), new HashMap<>());
    }

    @Transactional(readOnly = true)
    public List<ReversalRequestResponse> list(ReversalRequestStatus status) {
        Map<UUID, String> users = new HashMap<>();
        Map<UUID, String> studentNames = new HashMap<>();
        return requests.findByStatus(status).stream().map(r -> toResponse(r, users, studentNames)).toList();
    }

    /** Approves through the PAYMENT_REVERSAL workflow; the reversal runs when the last step approves. */
    @Transactional
    public ReversalRequestResponse approve(UUID requestId, String note) {
        PaymentReversalRequest request = require(requestId);
        if (request.getStatus() != ReversalRequestStatus.PENDING) {
            throw new BusinessRuleViolationException("REVERSAL_DECIDED", "This reversal request has already been decided.");
        }
        if (CurrentUser.userId().equals(request.getRequestedBy())) {
            throw new BusinessRuleViolationException("SAME_PERSON", "Someone other than the requester must approve the reversal.");
        }
        approvals.submit(ApprovalApi.PAYMENT_REVERSAL, ENTITY, requestId, "Reverse payment: " + request.getReason(),
                request.getPayment().getAmount(), request.getRequestedBy());
        approvals.decide(ApprovalApi.PAYMENT_REVERSAL, ENTITY, requestId, true, note);
        return toResponse(require(requestId), new HashMap<>(), new HashMap<>());
    }

    /** Runs the reversal once the workflow is fully approved (called from the approval listener). */
    @Transactional
    public void completeApproval(UUID requestId, UUID approver, String note) {
        PaymentReversalRequest request = require(requestId);
        Payment payment = request.getPayment();
        accounts.lock(payment.getStudentId());
        OffsetDateTime now = OffsetDateTime.now(clock);
        request.approve(approver, note, now);
        Payment locked = payments.findDetailed(payment.getId()).orElseThrow();
        String receipt = locked.receipt().map(r -> r.getReceiptNumber()).orElse(locked.getReference());
        List<FeeInvoice> affected = locked.reverse("REV-" + receipt, request.getReason(), approver, now);
        payments.flush();
        posting.refreshStatuses(affected);
        posting.applyCredit(locked.getStudentId());
        UUID schoolId = TenantContext.requireSchoolId();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("status", "REVERSED");
        details.put("reason", request.getReason());
        details.put("requestedBy", request.getRequestedBy().toString());
        details.put("amount", locked.getAmount().toPlainString());
        audit.record(new AuditActivity(schoolId, approver, AuditAction.REVERSE, "finance", "Payment", locked.getId(),
                Map.of("status", "CONFIRMED"), details));
        events.publishEvent(new PaymentReversedEvent(schoolId, locked.getId(), locked.getStudentId(), locked.getAmount(),
                request.getReason(), clock.instant()));
    }

    @Transactional
    public ReversalRequestResponse reject(UUID requestId, String note) {
        PaymentReversalRequest request = require(requestId);
        if (request.getStatus() != ReversalRequestStatus.PENDING) {
            throw new BusinessRuleViolationException("REVERSAL_DECIDED", "This reversal request has already been decided.");
        }
        approvals.submit(ApprovalApi.PAYMENT_REVERSAL, ENTITY, requestId, "Reverse payment: " + request.getReason(),
                request.getPayment().getAmount(), request.getRequestedBy());
        approvals.decide(ApprovalApi.PAYMENT_REVERSAL, ENTITY, requestId, false,
                note == null || note.isBlank() ? "Rejected" : note);
        return toResponse(require(requestId), new HashMap<>(), new HashMap<>());
    }

    /** Marks the request rejected (called from the approval listener). */
    @Transactional
    public void completeRejection(UUID requestId, UUID by, String note) {
        PaymentReversalRequest request = require(requestId);
        request.reject(by, note, OffsetDateTime.now(clock));
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.REJECT, "finance",
                ENTITY, requestId).withDetails(Map.of("note", note == null ? "" : note)));
    }

    private PaymentReversalRequest require(UUID id) {
        return requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Reversal request", id));
    }

    private ReversalRequestResponse toResponse(PaymentReversalRequest r, Map<UUID, String> users, Map<UUID, String> studentNames) {
        Payment p = r.getPayment();
        String student = studentNames.computeIfAbsent(p.getStudentId(),
                id -> students.findStudent(id).map(StudentsApi.StudentSummary::fullName).orElse(""));
        return new ReversalRequestResponse(r.getId(), p.getId(), p.receipt().map(x -> x.getReceiptNumber()).orElse(null),
                p.getStudentId(), student, p.getAmount(), p.getMethod().getName(), p.getReference(), r.getReason(),
                r.getRequestedBy(), userName(r.getRequestedBy(), users), r.getRequestedAt(), r.getStatus().name(),
                r.getDecidedBy(), r.getDecidedBy() == null ? null : userName(r.getDecidedBy(), users), r.getDecidedAt(),
                r.getDecisionNote());
    }

    private String userName(UUID userId, Map<UUID, String> cache) {
        return cache.computeIfAbsent(userId, id -> identity.findUser(id).map(UserAccountSummary::displayName).orElse(""));
    }
}
