package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.response.WebhookResponse;
import com.schoolmanagement.finance.application.port.PaymentGateway;
import com.schoolmanagement.finance.application.usecase.MobilePaymentUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Payment provider callbacks (public endpoint; the body must be signed with HMAC-SHA256 in X-Signature).
 * Repeated callbacks for the same transaction are answered 200 DUPLICATE and change nothing.
 */
@RestController
@RequestMapping("/api/v1/payments/webhooks")
@Tag(name = "Payment webhooks")
class PaymentWebhookController {

    private final MobilePaymentUseCase mobile;

    PaymentWebhookController(MobilePaymentUseCase mobile) {
        this.mobile = mobile;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Payment result from a provider (signed, idempotent)")
    WebhookResponse callback(@PathVariable String provider, @RequestBody String body,
                             @RequestHeader(name = "X-Signature", required = false) String signature) {
        return mobile.handleCallback(provider, body, signature);
    }

    @ExceptionHandler(PaymentGateway.InvalidCallbackException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    ProblemDetail invalid(PaymentGateway.InvalidCallbackException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
        problem.setTitle("Invalid payment callback");
        return problem;
    }
}
