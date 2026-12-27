package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.application.dto.request.RecordPaymentRequest;
import com.schoolmanagement.finance.application.dto.response.PaymentResponse;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentMethod;
import com.schoolmanagement.finance.domain.repository.PaymentMethodRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/** Manual payment entry by the accountant (cash, bank slip, mobile money seen on the statement). */
@Service
public class RecordPaymentUseCase {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentMethodRepository methods;
    private final PaymentPostingService posting;
    private final StudentsApi students;
    private final Clock clock;

    public RecordPaymentUseCase(PaymentMethodRepository methods, PaymentPostingService posting, StudentsApi students,
                                Clock clock) {
        this.methods = methods;
        this.posting = posting;
        this.students = students;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponse record(RecordPaymentRequest request) {
        StudentsApi.StudentSummary student = students.findStudent(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", request.studentId()));
        PaymentMethod method = methods.findById(request.paymentMethodId())
                .filter(PaymentMethod::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Payment method", request.paymentMethodId()));
        if (!method.isManualEntry()) {
            throw new BusinessRuleViolationException("METHOD_NOT_MANUAL", method.getName() + " payments arrive automatically.");
        }
        String reference = request.reference() == null ? "" : request.reference().trim();
        if (reference.isEmpty()) {
            if (!method.isCash()) {
                throw new BusinessRuleViolationException("REFERENCE_REQUIRED",
                        "Enter the " + method.getName() + " transaction or slip number.");
            }
            reference = "CASH-" + LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                    + String.format("%06d", RANDOM.nextInt(1_000_000));
        }
        OffsetDateTime when = request.paymentDate() == null ? OffsetDateTime.now(clock) : request.paymentDate();
        if (when.isAfter(OffsetDateTime.now(clock).plusMinutes(5))) {
            throw new BusinessRuleViolationException("FUTURE_PAYMENT", "The payment date cannot be in the future.");
        }
        String phone = null;
        if (request.payerPhone() != null && !request.payerPhone().isBlank()) {
            if (!PhoneNumbers.isValid(request.payerPhone())) {
                throw new BusinessRuleViolationException("INVALID_PHONE", "The payer's phone number is not valid.");
            }
            phone = PhoneNumbers.normalize(request.payerPhone());
        }
        Payment payment = posting.post(new PaymentPostingService.NewPayment(student.id(), request.amount(), method, reference,
                when, phone, request.payerName(), CurrentUser.userId()));
        return PaymentResponse.from(payment, student.fullName(), student.admissionNumber(), true, false);
    }
}
