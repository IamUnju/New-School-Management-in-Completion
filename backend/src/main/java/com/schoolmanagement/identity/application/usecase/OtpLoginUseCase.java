package com.schoolmanagement.identity.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.identity.application.OtpService;
import com.schoolmanagement.identity.application.SessionIssuer;
import com.schoolmanagement.identity.application.dto.response.LoginResponse;
import com.schoolmanagement.identity.application.dto.response.OtpRequestResponse;
import com.schoolmanagement.identity.OtpPurpose;
import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.UserRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.PhoneNumbers;
import com.schoolmanagement.shared.security.AuthenticationFailedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Parent sign-in with phone number + SMS code. Only accounts holding PORTAL_PARENT_ACCESS may use it.
 * The request step answers identically whether or not the number is registered (no enumeration).
 */
@Service
public class OtpLoginUseCase {

    static final String PARENT_PORTAL = "PORTAL_PARENT_ACCESS";

    private final UserRepository users;
    private final OtpService otp;
    private final SessionIssuer sessionIssuer;
    private final AuditApi audit;
    private final Clock clock;

    public OtpLoginUseCase(UserRepository users, OtpService otp, SessionIssuer sessionIssuer, AuditApi audit, Clock clock) {
        this.users = users;
        this.otp = otp;
        this.sessionIssuer = sessionIssuer;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OtpRequestResponse requestCode(String rawPhone) {
        String phone = normalize(rawPhone);
        otp.checkRequestAllowed(OtpPurpose.LOGIN, phone);
        if (!eligibleAccounts(phone).isEmpty()) {
            otp.issue(OtpPurpose.LOGIN, phone, phone);
        }
        return new OtpRequestResponse(otp.ttlSeconds());
    }

    @Transactional
    public LoginResponse verify(String rawPhone, String code) {
        String phone = normalize(rawPhone);
        otp.verify(OtpPurpose.LOGIN, phone, code);
        List<User> accounts = eligibleAccounts(phone);
        if (accounts.isEmpty()) {
            throw new AuthenticationFailedException("The code is invalid or has expired.");
        }
        if (accounts.size() > 1) {
            throw new BusinessRuleViolationException("MULTIPLE_ACCOUNTS",
                    "This phone number belongs to several accounts. Sign in with your username and password.");
        }
        User user = accounts.getFirst();
        LoginResponse response = sessionIssuer.issue(user);
        user.recordLogin(OffsetDateTime.now(clock));
        audit.record(new AuditActivity(user.getSchoolId(), user.getId(), AuditAction.LOGIN, "identity", "User",
                user.getId(), null, Map.of("method", "OTP")));
        return response;
    }

    private List<User> eligibleAccounts(String phone) {
        return users.findByPhoneAndActiveTrue(phone).stream()
                .filter(user -> user.permissionCodes().contains(PARENT_PORTAL))
                .toList();
    }

    private static String normalize(String rawPhone) {
        try {
            return PhoneNumbers.normalize(rawPhone);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("PHONE_INVALID", "Enter a valid phone number.");
        }
    }
}
