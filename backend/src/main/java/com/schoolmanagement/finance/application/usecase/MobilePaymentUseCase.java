package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.application.dto.request.MobilePaymentRequest;
import com.schoolmanagement.finance.application.dto.response.MobilePaymentResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentResponse;
import com.schoolmanagement.finance.application.dto.response.WebhookResponse;
import com.schoolmanagement.finance.application.port.PaymentGateway;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentMethod;
import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import com.schoolmanagement.finance.domain.repository.PaymentMethodRepository;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.repository.StudentFeeAccountRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Mobile money through the payment gateway: a USSD push to the payer's phone, and the provider's signed callback.
 * Callbacks are idempotent on (payment method, provider transaction id): a repeated callback changes nothing.
 */
@Service
public class MobilePaymentUseCase {

    private static final Logger log = LoggerFactory.getLogger(MobilePaymentUseCase.class);

    private final Map<String, PaymentGateway> gateways;
    private final PaymentGateway activeGateway;
    private final PaymentMethodRepository methods;
    private final PaymentRepository payments;
    private final StudentFeeAccountRepository accountRepository;
    private final FeeAccounts accounts;
    private final PaymentPostingService posting;
    private final StudentsApi students;
    private final TransactionTemplate transaction;

    public MobilePaymentUseCase(List<PaymentGateway> gateways, com.schoolmanagement.finance.application.FinanceProperties properties,
                                PaymentMethodRepository methods, PaymentRepository payments,
                                StudentFeeAccountRepository accountRepository, FeeAccounts accounts,
                                PaymentPostingService posting, StudentsApi students, PlatformTransactionManager transactions) {
        this.gateways = gateways.stream().collect(Collectors.toMap(g -> g.provider().toUpperCase(Locale.ROOT), Function.identity()));
        this.activeGateway = Optional.ofNullable(this.gateways.get(properties.gateway().provider()))
                .orElseThrow(() -> new IllegalStateException("Unknown payment gateway: " + properties.gateway().provider()));
        this.methods = methods;
        this.payments = payments;
        this.accountRepository = accountRepository;
        this.accounts = accounts;
        this.posting = posting;
        this.students = students;
        this.transaction = new TransactionTemplate(transactions);
    }

    public String activeProvider() {
        return activeGateway.provider();
    }

    @Transactional
    public MobilePaymentResponse requestPush(MobilePaymentRequest request) {
        StudentsApi.StudentSummary student = students.findStudent(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", request.studentId()));
        PaymentMethod method = methods.findByCode(request.methodCode().trim().toUpperCase(Locale.ROOT))
                .filter(m -> m.isActive() && "AGGREGATOR".equals(m.getProvider()))
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_MOBILE_MONEY",
                        "Choose a mobile money network (M-Pesa, Mixx by Yas, Airtel Money or HaloPesa)."));
        if (!PhoneNumbers.isValid(request.phone())) {
            throw new BusinessRuleViolationException("INVALID_PHONE", "The phone number is not valid.");
        }
        String phone = PhoneNumbers.normalize(request.phone());
        StudentFeeAccount account = accounts.ensure(student.id());
        PaymentGateway.PushResult result = activeGateway.requestPush(new PaymentGateway.PushRequest(account.getControlNumber(),
                request.amount(), account.getCurrencyCode(), phone, method.getCode(), "School fees " + student.fullName()));
        if (!result.completed()) {
            return new MobilePaymentResponse("SENT", result.requestId(), account.getControlNumber(), result.message(), null);
        }
        Payment payment = posting.post(new PaymentPostingService.NewPayment(student.id(), request.amount(), method,
                result.transactionId(), null, phone, student.fullName(), null));
        return new MobilePaymentResponse("COMPLETED", result.requestId(), account.getControlNumber(), result.message(),
                PaymentResponse.from(payment, student.fullName(), student.admissionNumber(), true, false));
    }

    /**
     * Handles a provider callback. No user is signed in: the school is found from the control number, then the
     * payment is posted inside that school.
     *
     * @throws PaymentGateway.InvalidCallbackException when the signature does not verify (401)
     */
    public WebhookResponse handleCallback(String provider, String rawBody, String signature) {
        PaymentGateway gateway = Optional.ofNullable(gateways.get(provider.toUpperCase(Locale.ROOT)))
                .orElseThrow(() -> new ResourceNotFoundException("Unknown payment provider: " + provider));
        PaymentGateway.Callback callback = gateway.readCallback(rawBody, signature);
        if (!callback.successful()) {
            log.info("Payment callback {} from {} was not successful; nothing recorded", callback.transactionId(), provider);
            return new WebhookResponse("IGNORED", null, null);
        }
        UUID schoolId = accountRepository.findSchoolIdOfControlNumber(callback.reference()).map(UUID::fromString)
                .orElseThrow(() -> new BusinessRuleViolationException("UNKNOWN_REFERENCE",
                        "No student has control number " + callback.reference() + "."));
        return TenantContext.callAsSchool(schoolId, () -> transaction.execute(status -> {
            StudentFeeAccount account = accountRepository.findByControlNumber(callback.reference().trim().toUpperCase(Locale.ROOT))
                    .orElseThrow(() -> new BusinessRuleViolationException("UNKNOWN_REFERENCE", "Unknown control number."));
            PaymentMethod method = methods.findByCode(callback.methodCode() == null ? "" : callback.methodCode().toUpperCase(Locale.ROOT))
                    .orElseThrow(() -> new BusinessRuleViolationException("UNKNOWN_METHOD", "Unknown payment channel " + callback.methodCode()));
            accounts.lock(account.getStudentId());
            Optional<Payment> existing = payments.findByMethodIdAndReference(method.getId(), callback.transactionId());
            if (existing.isPresent()) {
                return new WebhookResponse("DUPLICATE", existing.get().getId(),
                        existing.get().receipt().map(r -> r.getReceiptNumber()).orElse(null));
            }
            String phone = callback.phone() != null && PhoneNumbers.isValid(callback.phone()) ? PhoneNumbers.normalize(callback.phone()) : null;
            Payment payment = posting.post(new PaymentPostingService.NewPayment(account.getStudentId(), callback.amount(), method,
                    callback.transactionId(), callback.paidAt(), phone, callback.payerName(), null));
            return new WebhookResponse("RECORDED", payment.getId(), payment.getReceipt().getReceiptNumber());
        }));
    }
}
